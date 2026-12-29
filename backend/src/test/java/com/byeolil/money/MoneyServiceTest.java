package com.byeolil.money;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.byeolil.money.Account.Type;
import com.byeolil.web.ApiException;
import com.byeolil.web.IngestController;
import com.byeolil.web.IngestController.AccountIn;
import com.byeolil.web.IngestController.AssetsIn;
import com.byeolil.web.IngestController.BudgetIn;
import com.byeolil.web.IngestController.CustomerIn;
import com.byeolil.web.IngestController.Period;
import com.byeolil.web.IngestController.TxBatch;
import com.byeolil.web.IngestController.TxIn;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:money;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH")
@ActiveProfiles("test")
@Transactional
class MoneyServiceTest {

    @Autowired IngestController ingest;
    @Autowired MoneyService money;
    @Autowired LedgerService ledger;
    @Autowired com.byeolil.mapper.TxMapper txs;

    private static TxIn tx(String id, String at, long amount, String category) {
        return new TxIn(id, 1, LocalDateTime.parse(at), amount, category, "가게");
    }

    private void load() {
        ingest.customers(List.of(new CustomerIn(1, "가", 1990, "서울", "010-0000-0001", List.of()),
                new CustomerIn(2, "나", 1990, "서울", "010-0000-0002", List.of())));
        ingest.transactions(new TxBatch(List.of(
                tx("1", "2026-08-10T12:00:00", 5_000, "마트"),
                tx("2", "2026-08-25T12:00:00", 70_000, "마트"),
                tx("3", "2026-09-02T12:00:00", 1_000, "교통"),
                tx("4", "2026-09-05T12:00:00", 9_000, "마트"),
                tx("5", "2026-09-30T12:00:00", 99_000, "마트"))));
        // 시계는 배치 기준일 다음 날 아침 8시, 즉 9월 21일 08:00이 된다
        LocalDate end = LocalDate.of(2026, 9, 20);
        ingest.finish(new Period(end.minusDays(40), end.minusDays(5), end, end.plusDays(15)));
        ingest.assets(new AssetsIn(List.of(new AccountIn(1, Type.CHECKING, "통장", 300),
                new AccountIn(1, Type.LOAN, "대출", 500)), List.of(new BudgetIn(1, 20_000))));
    }

    @Test
    void 순자산은_빚을_빼고_이번_달_소비는_지금까지만_세며_지난달과_같은_날까지_비교한다() {
        load();
        var m = money.of(1);
        assertThat(m.assets()).isEqualTo(300);
        assertThat(m.debts()).isEqualTo(500);
        assertThat(m.net()).isEqualTo(-200);
        assertThat(m.spent()).isEqualTo(10_000);
        assertThat(m.previousSpent()).isEqualTo(5_000);
        assertThat(m.categories()).extracting("name").containsExactly("마트", "교통");
        assertThat(m.months()).hasSize(6).extracting("amount").endsWith(75_000L, 10_000L);
    }

    @Test
    void 다시_적재해도_사용자가_바꾼_값은_그대로다() {
        load();
        money.setBudget(1, 30_000);
        ingest.assets(new AssetsIn(List.of(new AccountIn(1, Type.CHECKING, "통장", 999)), List.of(new BudgetIn(1, 1))));
        assertThat(money.of(1).budget()).isEqualTo(30_000);
        assertThat(money.of(1).assets()).isEqualTo(300);
    }

    @Test
    void 다른_고객의_자산은_고치거나_지울_수_없고_이름은_겹칠_수_없다() {
        load();
        long id = money.of(1).accounts().get(0).id();
        assertThatThrownBy(() -> money.delete(2, id)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> money.edit(Account.manual(id, 2, Type.SAVING, "뺏기", 0, null, null, null))).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> money.add(Account.manual(0, 1, Type.SAVING, "통장", 0, null, null, null))).isInstanceOf(ApiException.class);
        assertThat(money.of(1).accounts()).hasSize(2);
    }

    @Test
    void 자산_상세를_적을_수_있고_잔액이_바뀔_때만_기록이_남으며_다른_고객은_볼_수_없다() {
        load();
        long id = money.of(1).accounts().get(0).id();
        var rate = new java.math.BigDecimal("3.50");
        var end = LocalDate.of(2027, 3, 2);
        money.edit(Account.manual(id, 1, Type.SAVING, "통장", 300, "별빛은행", rate, end));
        assertThat(money.changes(1, id)).isEmpty();
        money.edit(Account.manual(id, 1, Type.SAVING, "통장", 700, "별빛은행", rate, end));
        assertThat(money.of(1).accounts().get(0)).isEqualTo(Account.manual(id, 1, Type.SAVING, "통장", 700, "별빛은행", rate, end));
        assertThat(money.changes(1, id)).singleElement().satisfies(c -> {
            assertThat(c.before()).isEqualTo(300);
            assertThat(c.after()).isEqualTo(700);
        });
        assertThatThrownBy(() -> money.changes(2, id)).isInstanceOf(ApiException.class);
        money.delete(1, id);
        assertThat(money.of(1).accounts()).hasSize(1);
    }

    private static Entry manual(long id, Entry.Kind kind, String date, long amount) {
        return new Entry(Entry.Source.MANUAL, id, kind, LocalDate.parse(date).atStartOfDay(), amount, "기타", "직접", null);
    }

    @Test
    void 직접_적은_지출은_합계에_들어가고_수입은_따로_세며_안부_탐지용_결제에는_섞이지_않는다() {
        load();
        ledger.add(1, manual(0, Entry.Kind.EXPENSE, "2026-09-21", 2_000));
        ledger.add(1, manual(0, Entry.Kind.INCOME, "2026-09-10", 50_000));
        assertThat(money.of(1).spent()).isEqualTo(12_000);
        assertThat(money.of(1).income()).isEqualTo(50_000);
        assertThat(money.of(1).months()).extracting("income").endsWith(0L, 50_000L);
        var m = ledger.month(1, null);
        assertThat(m.expense()).isEqualTo(12_000);
        assertThat(m.income()).isEqualTo(50_000);
        assertThat(m.entries()).hasSize(4);
        assertThat(txs.recent(1, LocalDateTime.parse("2026-09-21T23:00:00"), 10)).hasSize(4);
    }

    @Test
    void 카드_결제는_분류만_바뀌고_원본은_그대로다() {
        load();
        Entry card = ledger.month(1, null).entries().get(0);
        ledger.note(1, card.id(), "외식", "모임");
        ledger.note(1, card.id(), "선물", null);
        assertThat(ledger.month(1, null).entries().get(0).category()).isEqualTo("선물");
        assertThat(money.of(1).categories()).extracting("name").contains("선물");
        assertThat(txs.recent(1, LocalDateTime.parse("2026-09-21T08:00:00"), 1).get(0).category()).isEqualTo("마트");
        assertThatThrownBy(() -> ledger.note(2, card.id(), "선물", null)).isInstanceOf(ApiException.class);
    }

    @Test
    void 내역은_본인_것만_고칠_수_있고_앞날은_적을_수_없다() {
        load();
        ledger.add(1, manual(0, Entry.Kind.EXPENSE, "2026-09-20", 2_000));
        long id = ledger.month(1, null).entries().stream().filter(e -> e.source() == Entry.Source.MANUAL).findFirst().orElseThrow().id();
        assertThatThrownBy(() -> ledger.edit(2, manual(id, Entry.Kind.EXPENSE, "2026-09-20", 1))).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> ledger.delete(2, id)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> ledger.add(1, manual(0, Entry.Kind.EXPENSE, "2026-09-22", 1))).isInstanceOf(ApiException.class);
        ledger.edit(1, manual(id, Entry.Kind.EXPENSE, "2026-08-31", 3_000));
        assertThat(money.of(1).spent()).isEqualTo(10_000);
        ledger.delete(1, id);
        assertThat(ledger.month(1, java.time.YearMonth.of(2026, 8)).entries()).hasSize(2);
    }
}
