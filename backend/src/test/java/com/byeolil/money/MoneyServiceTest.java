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
        assertThatThrownBy(() -> money.edit(new Account(id, 2, Type.SAVING, "뺏기", 0))).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> money.add(new Account(0, 1, Type.SAVING, "통장", 0))).isInstanceOf(ApiException.class);
        assertThat(money.of(1).accounts()).hasSize(2);
    }
}
