package com.byeolil.risk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.byeolil.mapper.CaseMapper;
import com.byeolil.money.Entry;
import com.byeolil.money.LedgerService;
import com.byeolil.risk.RiskService.Status;
import com.byeolil.web.ApiException;
import com.byeolil.web.IngestController;
import com.byeolil.web.IngestController.CustomerIn;
import com.byeolil.web.IngestController.GuardianIn;
import com.byeolil.web.IngestController.Period;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:risk;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH")
@ActiveProfiles("test")
@Transactional
class RiskServiceTest {

    private static final LocalDate END = LocalDate.of(2026, 9, 20);
    @Autowired IngestController ingest;
    @Autowired LedgerService ledger;
    @Autowired RiskService risks;
    @Autowired CaseMapper cases;

    @BeforeEach
    void load() {
        ingest.customers(List.of(new CustomerIn(1, "가", 1950, "서울", "010-0000-0001",
                        List.of(new GuardianIn("나", "자녀", "010-0000-1001"))),
                new CustomerIn(2, "다", 1990, "서울", "010-0000-0002", List.of())));
        ingest.finish(new Period(END.minusDays(40), END.minusDays(5), END, END.plusDays(15)));
        ledger.add(1, entry(0, 2_000_000));
    }

    private static Entry entry(long id, long amount) {
        return new Entry(Entry.Source.MANUAL, id, Entry.Kind.EXPENSE, END.atStartOfDay(), amount, "기타", "이체", null);
    }

    @Test
    void 답을_저장하고_되돌릴_수_있으며_보호자에게_저절로_알리지_않는다() {
        String key = risks.alerts(1).get(0).key();
        risks.answer(1, key, Status.SUSPECT);
        assertThat(risks.alerts(1)).extracting("status").containsExactly(Status.SUSPECT);
        assertThat(cases.findActive(1)).isNull();
        risks.answer(1, key, Status.SAFE);
        assertThat(risks.alerts(1)).extracting("status").containsExactly(Status.SAFE);
        risks.answer(1, key, Status.OPEN);
        assertThat(risks.alerts(1)).extracting("status").containsExactly(Status.OPEN);
    }

    @Test
    void 금액을_고치면_다시_묻는다() {
        RiskService.Alert a = risks.alerts(1).get(0);
        risks.answer(1, a.key(), Status.SAFE);
        ledger.edit(1, entry(a.entry().id(), 9_000_000));
        assertThat(risks.alerts(1)).extracting("status").containsExactly(Status.OPEN);
    }

    @Test
    void 남의_알림에는_답할_수_없다() {
        assertThat(risks.alerts(2)).isEmpty();
        String key = risks.alerts(1).get(0).key();
        assertThatThrownBy(() -> risks.answer(2, key, Status.SAFE)).isInstanceOf(ApiException.class);
    }
}
