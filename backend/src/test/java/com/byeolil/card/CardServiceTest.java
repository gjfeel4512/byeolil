package com.byeolil.card;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.byeolil.card.CardService.View;
import com.byeolil.card.SharedCard.Kind;
import com.byeolil.mapper.CustomerMapper;
import com.byeolil.mapper.SystemMapper;
import com.byeolil.mapper.TxMapper;
import com.byeolil.money.LedgerService;
import com.byeolil.service.SimulationService;
import com.byeolil.web.ApiException;
import com.byeolil.web.IngestController;
import com.byeolil.web.IngestController.MemberIn;
import com.byeolil.web.IngestController.MembersIn;
import com.byeolil.web.IngestController.Period;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:cards;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH")
@ActiveProfiles("test")
@Transactional
class CardServiceTest {

    private static final long PARENT = 1;
    private static final long CHILD = 2;
    private static final long A = 3;
    private static final long B = 4;
    private static final long C = 5;
    @Autowired IngestController ingest;
    @Autowired CardService cards;
    @Autowired LedgerService ledger;
    @Autowired SimulationService simulation;
    @Autowired SystemMapper system;
    @Autowired CustomerMapper customers;
    @Autowired TxMapper txs;

    /** 시계는 2026-09-21 08:00. */
    @BeforeEach
    void load() {
        ingest.members(new MembersIn("pw", List.of(m(PARENT, 1980, "parent"), m(CHILD, 2012, "child"),
                m(A, 1996, "a"), m(B, 1995, "b"), m(C, 1994, "c")), List.of(), List.of()));
        LocalDate end = LocalDate.of(2026, 9, 20);
        ingest.finish(new Period(end.minusDays(40), end.minusDays(5), end, end.plusDays(15)));
    }

    private static MemberIn m(long id, int birthYear, String loginId) {
        return new MemberIn(id, "이름" + id, birthYear, "서울", "010-0000-000" + id, loginId);
    }

    private long connect(Kind kind, long owner, long partner, String loginId) {
        cards.invite(owner, kind, loginId);
        long id = only(partner).id();
        cards.accept(partner, id);
        return id;
    }

    private View only(long customerId) {
        List<View> list = cards.of(customerId).cards();
        assertThat(list).hasSize(1);
        return list.get(0);
    }

    private static void refused(ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOf(ApiException.class);
    }

    @Test
    void 수락하기_전에는_이름도_결제도_쓸_수_없고_초대한_사람이_대신_수락할_수_없다() {
        cards.invite(PARENT, Kind.FAMILY, "child");
        long id = only(PARENT).id();
        assertThat(only(PARENT).other()).isEqualTo("child");
        refused(() -> cards.accept(PARENT, id));
        refused(() -> cards.pay(CHILD, id, 1_000, "가게", "식당"));
        refused(() -> cards.control(PARENT, id, true, null));
        refused(() -> cards.accept(A, id));
        cards.accept(CHILD, id);
        assertThat(only(PARENT).other()).isEqualTo("이름2");
    }

    @Test
    void 초대_조건에_맞지_않으면_이유를_구분하지_않고_거절한다() {
        for (var bad : List.of("child", "nobody", "a")) {
            assertThatThrownBy(() -> cards.invite(A, Kind.COUPLE, bad)).hasMessageContaining("초대할 수 없는 아이디");
        }
        refused(() -> cards.invite(PARENT, Kind.FAMILY, "a"));
        refused(() -> cards.invite(CHILD, Kind.FAMILY, "parent"));
        cards.invite(PARENT, Kind.FAMILY, "child");
        refused(() -> cards.invite(PARENT, Kind.FAMILY, "child"));
    }

    @Test
    void 부모가_정한_한도와_중지는_자녀_결제에_바로_적용되고_기록이_남는다() {
        long id = connect(Kind.FAMILY, PARENT, CHILD, "child");
        cards.control(PARENT, id, false, 10_000L);
        assertThat(cards.pay(CHILD, id, 7_000, "분식", "식당")).isNull();
        assertThat(cards.pay(CHILD, id, 3_001, "분식", "식당")).contains("한도");
        assertThat(cards.pay(CHILD, id, 3_000, "분식", "식당")).isNull();
        cards.control(PARENT, id, true, null);
        assertThat(cards.pay(CHILD, id, 1, "분식", "식당")).contains("중지");
        assertThat(only(PARENT).spent()).isEqualTo(10_000);
        assertThat(only(PARENT).payments()).hasSize(4);
        assertThat(only(CHILD).events()).extracting("message").anyMatch(x -> x.toString().contains("중지"));
        assertThat(ledger.month(CHILD, null).expense()).isEqualTo(10_000);
        assertThat(ledger.month(PARENT, null).expense()).isZero();
        refused(() -> cards.control(CHILD, id, false, null));
        refused(() -> cards.end(CHILD, id));
        refused(() -> cards.pay(PARENT, id, 1, "가게", "식당"));
        cards.control(PARENT, id, false, null);
        assertThat(cards.pay(CHILD, id, 50_000, "서점", "기타")).isNull();
    }

    @Test
    void 자녀가_성인이_되면_부모는_볼_수도_멈출_수도_없다() {
        long id = connect(Kind.FAMILY, PARENT, CHILD, "child");
        cards.pay(CHILD, id, 1_000, "분식", "식당");
        cards.control(PARENT, id, true, 1L);
        system.setClock(LocalDateTime.parse("2031-01-01T08:00:00"));
        assertThat(only(PARENT).grownUp()).isTrue();
        assertThat(only(PARENT).payments()).isEmpty();
        refused(() -> cards.control(PARENT, id, true, null));
        assertThat(cards.pay(CHILD, id, 5_000, "가게", "식당")).isNull();
        cards.end(CHILD, id);
        assertThat(cards.of(CHILD).cards()).isEmpty();
    }

    @Test
    void 연인은_반씩_정산하고_받을_사람만_확인할_수_있으며_상대_카드를_멈출_수_없다() {
        long id = connect(Kind.COUPLE, A, B, "b");
        cards.pay(A, id, 30_001, "식당", "식당");
        cards.pay(B, id, 10_000, "카페", "카페");
        assertThat(only(A).settlement()).isEqualTo(new CardService.Settlement(10_000, true, 2));
        assertThat(only(B).settlement().receive()).isFalse();
        assertThat(ledger.month(A, null).expense()).isEqualTo(15_001 + 5_000);
        assertThat(ledger.month(B, null).expense()).isEqualTo(15_000 + 5_000);
        refused(() -> cards.settle(B, id, 10_000));
        refused(() -> cards.settle(A, id, 9_999));
        cards.settle(A, id, 10_000);
        refused(() -> cards.settle(A, id, 0));
        assertThat(only(B).settlement().count()).isZero();
        refused(() -> cards.control(A, id, true, null));
        refused(() -> cards.pay(C, id, 1, "가게", "식당"));
        refused(() -> cards.settle(C, id, 0));
        cards.end(B, id);
        assertThat(cards.of(A).cards()).isEmpty();
        refused(() -> cards.pay(A, id, 1, "가게", "식당"));
    }

    @Test
    void 연인_카드는_한_사람과만_연결된다() {
        cards.invite(C, Kind.COUPLE, "b");
        long fromC = only(B).id();
        connectSecond();
        refused(() -> cards.accept(B, fromC));
        refused(() -> cards.invite(B, Kind.COUPLE, "c"));
    }

    private void connectSecond() {
        cards.invite(A, Kind.COUPLE, "b");
        long fromA = only(A).id();
        cards.accept(B, fromA);
    }

    @Test
    void 가족_연인_회원은_안부_대상이_아니고_본인이_낸_공동_결제만_활동으로_센다() {
        assertThat(customers.findAll()).isEmpty();
        long id = connect(Kind.COUPLE, A, B, "b");
        cards.pay(A, id, 1_000, "식당", "식당");
        LocalDateTime from = LocalDateTime.parse("2026-09-01T00:00:00");
        assertThat(txs.findBetween(A, from, from.plusMonths(1))).hasSize(1);
        assertThat(txs.findBetween(B, from, from.plusMonths(1))).isEmpty();
    }

    @Test
    void 시연을_되돌리면_시연하면서_한_결제만_지워진다() {
        long id = connect(Kind.COUPLE, A, B, "b");
        LocalDateTime start = simulation.now();
        system.setClock(start.minusDays(1));
        cards.pay(A, id, 1_000, "식당", "식당");
        system.setClock(start);
        cards.pay(A, id, 2_000, "식당", "식당");
        simulation.advance(1);
        cards.pay(A, id, 3_000, "식당", "식당");
        simulation.reset();
        assertThat(only(A).payments()).extracting("amount").containsExactly(1_000L);
    }
}
