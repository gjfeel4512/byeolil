package com.byeolil;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.byeolil.domain.CaseStatus;
import com.byeolil.domain.SafetyCase;
import com.byeolil.mapper.CaseMapper;
import com.byeolil.mapper.CustomerMapper;
import com.byeolil.mapper.TxMapper;
import com.byeolil.service.CaseService;
import com.byeolil.service.DailyBatch;
import com.byeolil.service.EvaluationService;
import com.byeolil.service.SimulationService;
import com.byeolil.web.ApiException;
import com.byeolil.web.CustomerController;
import com.byeolil.web.IngestController;
import com.byeolil.web.IngestController.CustomerIn;
import com.byeolil.web.IngestController.GuardianIn;
import com.byeolil.web.IngestController.Period;
import com.byeolil.web.IngestController.TxBatch;
import com.byeolil.web.IngestController.TxIn;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** 수집부터 보호자 알림까지 실제 DB(메모리 H2)로 확인한다. */
@SpringBootTest
@ActiveProfiles("test")
class FlowTest {

    private static final LocalDate EVAL_END = LocalDate.of(2026, 9, 30);
    @Autowired IngestController ingest;
    @Autowired CustomerController customerApi;
    @Autowired SimulationService simulation;
    @Autowired CaseService caseService;
    @Autowired DailyBatch batch;
    @Autowired EvaluationService evaluation;
    @Autowired CaseMapper cases;
    @Autowired CustomerMapper customers;
    @Autowired TxMapper txs;

    /** 고객 1은 EVAL_END 이후 결제가 끊기고, 고객 2는 계속 결제하다가 10-01에 고액 결제를 한다. */
    @BeforeEach
    void load() {
        ingest.customers(List.of(
                new CustomerIn(1, "가", 1950, "서울", "010-0000-0001", List.of(
                        new GuardianIn("나", "자녀", "010-0000-1001"), new GuardianIn("다", "이웃", "010-0000-2001"))),
                new CustomerIn(2, "라", 1995, "부산", "010-0000-0002",
                        List.of(new GuardianIn("마", "부모", "010-0000-1002")))));
        ingest.transactions(batch());
        ingest.finish(new Period(EVAL_END.minusDays(60), EVAL_END.minusDays(10), EVAL_END, EVAL_END.plusDays(8)));
    }

    private static TxBatch batch() {
        List<TxIn> list = new ArrayList<>();
        for (int i = -60; i <= 8; i++) {
            LocalDate d = EVAL_END.plusDays(i);
            if (i <= 0) {
                list.add(new TxIn("A" + i, 1, d.atTime(12, 0), 10_000, "마트", "가게"));
            }
            list.add(new TxIn("B" + i, 2, d.atTime(12, 0), i == 1 ? 900_000 : 10_000, "마트", "가게"));
        }
        return new TxBatch(list);
    }

    private SafetyCase only(long customerId) {
        List<SafetyCase> list = cases.findByCustomer(customerId);
        assertThat(list).hasSize(1);
        return list.get(0);
    }

    private void untilGapCase() {
        simulation.nextDay();
        simulation.nextDay();
        assertThat(cases.findActive(1)).isNull();
        simulation.nextDay();
        assertThat(cases.findActive(1).status()).isEqualTo(CaseStatus.SELF_CHECK);
    }

    @Test
    void 같은_거래를_다시_보내면_저장하지_않는다() {
        assertThat(ingest.transactions(batch())).containsEntry("inserted", 0);
    }

    @Test
    void 무응답이면_보호자에게_알리고_실패한_발송은_재시도한다() {
        untilGapCase();
        simulation.advance(5);
        assertThat(only(1).status()).isEqualTo(CaseStatus.SELF_CHECK);
        simulation.advance(1);
        assertThat(only(1).status()).isEqualTo(CaseStatus.GUARDIAN_NOTIFIED);

        var sent = cases.notifications(only(1).id());
        assertThat(sent).extracting("status").containsExactly("SENT", "SENT", "PENDING");
        simulation.advance(1);
        sent = cases.notifications(only(1).id());
        assertThat(sent).extracting("status").containsOnly("SENT");
        assertThat(sent.get(2).attempts()).isEqualTo(2);
    }

    @Test
    void 진행_중이면_다음_날에도_새로_열지_않고_재실행해도_늘지_않는다() {
        untilGapCase();
        var again = batch.runDay(EVAL_END.plusDays(3), simulation.now());
        assertThat(again.cases()).isZero();
        simulation.nextDay();
        assertThat(only(1).status()).isEqualTo(CaseStatus.GUARDIAN_NOTIFIED);
        assertThat(cases.notifications(only(1).id())).hasSize(3);
    }

    @Test
    void 별일_없다고_답하면_스누즈_기간_동안_다시_묻지_않는다() {
        untilGapCase();
        caseService.confirmSafe(cases.findActive(1).id(), simulation.now());
        simulation.nextDay();
        simulation.nextDay();
        assertThat(only(1).status()).isEqualTo(CaseStatus.RESOLVED_SAFE);
        simulation.nextDay();
        assertThat(cases.findByCustomer(1)).hasSize(2);
    }

    @Test
    void 고액_결제는_무응답이어도_보호자에게_알리지_않는다() {
        simulation.nextDay();
        assertThat(cases.findActive(2).code().name()).isEqualTo("SPIKE");
        simulation.advance(6);
        assertThat(only(2).status()).isEqualTo(CaseStatus.CLOSED_NO_RESPONSE);
        assertThat(cases.notifications(only(2).id())).hasSize(1);
    }

    @Test
    void 도움_요청은_바로_보호자에게_가고_두_번_눌러도_알림은_한_번이다() {
        customerApi.help(1);
        customerApi.help(1);
        assertThat(only(1).status()).isEqualTo(CaseStatus.GUARDIAN_NOTIFIED);
        assertThat(cases.notifications(only(1).id())).hasSize(2);
    }

    @Test
    void 동시에_별일_없어요를_눌러도_한_번만_처리된다() throws Exception {
        untilGapCase();
        long id = cases.findActive(1).id();
        Callable<Boolean> press = () -> {
            try {
                caseService.confirmSafe(id, simulation.now());
                return true;
            } catch (ApiException e) {
                return false;
            }
        };
        var pool = Executors.newFixedThreadPool(8);
        try {
            int ok = 0;
            for (var f : pool.invokeAll(java.util.Collections.nCopies(8, press))) {
                ok += f.get() ? 1 : 0;
            }
            assertThat(ok).isEqualTo(1);
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void 마지막_보호자는_지울_수_없다() {
        long guardian = customers.guardians(2).get(0).id();
        assertThatThrownBy(() -> customerApi.deleteGuardian(2, guardian)).isInstanceOf(ApiException.class);
    }

    @Test
    void 데이터가_끝나면_더_진행하지_않는다() {
        for (int i = 0; i < 8; i++) {
            simulation.nextDay();
        }
        assertThatThrownBy(simulation::nextDay).isInstanceOf(ApiException.class);
    }
}
