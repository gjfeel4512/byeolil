package com.byeolil.bank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.byeolil.mapper.MoneyMapper;
import com.byeolil.money.Account;
import com.byeolil.money.MoneyService;
import com.byeolil.service.SimulationService;
import com.byeolil.web.ApiException;
import com.byeolil.web.IngestController;
import com.byeolil.web.IngestController.CustomerIn;
import com.byeolil.web.IngestController.Period;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:bank;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH")
@ActiveProfiles("test")
@Transactional
class BankServiceTest {

    private static final String BANK = "HANGYEOL";

    @Autowired IngestController ingest;
    @Autowired BankService banks;
    @Autowired MoneyService money;
    @Autowired MoneyMapper mapper;
    @Autowired SimulationService simulation;

    @BeforeEach
    void load() {
        ingest.customers(List.of(new CustomerIn(1, "가", 1990, "서울", "010-0000-0001", List.of()),
                new CustomerIn(2, "나", 1990, "서울", "010-0000-0002", List.of())));
        LocalDate end = LocalDate.of(2026, 9, 20);
        ingest.finish(new Period(end.minusDays(40), end.minusDays(5), end, end.plusDays(15)));
    }

    private BankApi.Product product(boolean available) {
        return banks.find(1, BANK).stream().map(BankService.Found::product).filter(p -> p.available() == available)
                .findFirst().orElseThrow();
    }

    @Test
    void 고른_상품만_가져오고_다시_골라도_두_번_들어가지_않으며_남의_자산은_그대로다() {
        BankApi.Product p = product(true);
        banks.link(1, BANK, Set.of(p.key()));
        banks.link(1, BANK, Set.of(p.key()));
        assertThat(money.of(1).accounts()).singleElement().satisfies(a -> {
            assertThat(a.balance()).isEqualTo(p.balance());
            assertThat(a.institution()).isEqualTo("한결은행");
            assertThat(a.bankKey()).contains("***");
        });
        assertThat(money.of(2).accounts()).isEmpty();
        assertThat(banks.banks(1)).filteredOn(b -> b.linked() == 1).extracting("code").containsExactly(BANK);
    }

    @Test
    void 조회가_안_되는_상품과_없는_은행은_가져올_수_없다() {
        assertThatThrownBy(() -> banks.link(1, BANK, Set.of(product(false).key()))).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> banks.link(1, BANK, Set.of("없는 번호"))).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> banks.find(1, "NONE")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> banks.sync(1, BANK)).isInstanceOf(ApiException.class);
        assertThat(money.of(1).accounts()).isEmpty();
    }

    @Test
    void 가져온_자산은_고칠_수_없고_다시_조회하면_은행_값으로_바뀌며_기록이_남는다() {
        BankApi.Product p = product(true);
        banks.link(1, BANK, Set.of(p.key()));
        Account a = money.of(1).accounts().get(0);
        assertThatThrownBy(() -> money.edit(Account.manual(a.id(), 1, a.type(), a.name(), 1, null, null, null)))
                .isInstanceOf(ApiException.class);
        mapper.update(new Account(a.id(), 1, a.type(), a.name(), 1, a.institution(), a.rate(), a.maturesOn(),
                a.bankCode(), a.bankKey(), a.syncedAt()));
        banks.sync(1, BANK);
        assertThat(money.of(1).accounts().get(0).balance()).isEqualTo(p.balance());
        assertThat(money.changes(1, a.id())).singleElement().extracting("before", "after").containsExactly(1L, p.balance());
    }

    @Test
    void 연결을_끊으면_자산은_남고_직접_고칠_수_있다() {
        banks.link(1, BANK, Set.of(product(true).key()));
        banks.unlink(1, BANK);
        Account a = money.of(1).accounts().get(0);
        assertThat(a.bankCode()).isNull();
        money.edit(Account.manual(a.id(), 1, a.type(), a.name(), 5, null, null, null));
        assertThat(money.of(1).accounts().get(0).balance()).isEqualTo(5);
    }
}
