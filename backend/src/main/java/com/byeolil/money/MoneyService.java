package com.byeolil.money;

import com.byeolil.mapper.CustomerMapper;
import com.byeolil.mapper.MoneyMapper;
import com.byeolil.service.SimulationService;
import com.byeolil.web.ApiException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 자산과 이번 달 소비를 한 번에 계산한다. 화면과 별이가 같은 값을 쓴다. */
@Service
public class MoneyService {

    private static final int MONTHS = 6;
    private static final int MAX_ACCOUNTS = 20;

    public record Category(String name, long amount) {
    }

    public record Month(YearMonth month, long amount, long income) {
    }

    /** previousSpent는 지난달 1일부터 같은 날짜, 같은 시각까지의 합계라 이번 달과 바로 비교할 수 있다. */
    public record Money(LocalDateTime now, List<Account> accounts, long assets, long debts, long net, long spent, long income,
                        long previousSpent, Long budget, List<Category> categories, List<Month> months, List<Entry> recent) {
    }

    private final MoneyMapper money;
    private final CustomerMapper customers;
    private final LedgerService ledger;
    private final SimulationService simulation;

    public MoneyService(MoneyMapper money, CustomerMapper customers, LedgerService ledger, SimulationService simulation) {
        this.money = money;
        this.customers = customers;
        this.ledger = ledger;
        this.simulation = simulation;
    }

    public Money of(long customerId) {
        require(customerId);
        LocalDateTime now = simulation.now();
        YearMonth current = YearMonth.from(now);
        LocalDate first = current.minusMonths(MONTHS - 1L).atDay(1);
        List<Entry> all = ledger.between(customerId, first.atStartOfDay(), current.plusMonths(1).atDay(1).atStartOfDay());
        List<Entry> history = all.stream().filter(e -> e.kind() == Entry.Kind.EXPENSE).toList();

        Map<YearMonth, Long> byMonth = byMonth(all, Entry.Kind.EXPENSE);
        Map<YearMonth, Long> incomes = byMonth(all, Entry.Kind.INCOME);
        List<Month> months = IntStream.range(0, MONTHS).mapToObj(i -> current.minusMonths(MONTHS - 1L - i))
                .map(m -> new Month(m, byMonth.getOrDefault(m, 0L), incomes.getOrDefault(m, 0L))).toList();
        List<Category> categories = history.stream().filter(t -> YearMonth.from(t.at()).equals(current))
                .collect(Collectors.groupingBy(Entry::category, Collectors.summingLong(Entry::amount)))
                .entrySet().stream().map(e -> new Category(e.getKey(), e.getValue()))
                .sorted(Comparator.comparingLong(Category::amount).reversed()).toList();
        LocalDateTime sameTimeLastMonth = now.minusMonths(1);
        long previous = history.stream().filter(t -> YearMonth.from(t.at()).equals(current.minusMonths(1)))
                .filter(t -> !t.at().isAfter(sameTimeLastMonth)).mapToLong(Entry::amount).sum();

        List<Account> accounts = money.accounts(customerId);
        long debts = accounts.stream().filter(a -> a.type() == Account.Type.LOAN).mapToLong(Account::balance).sum();
        long assets = accounts.stream().mapToLong(Account::balance).sum() - debts;
        return new Money(now, accounts, assets, debts, assets - debts, byMonth.getOrDefault(current, 0L),
                incomes.getOrDefault(current, 0L), previous, money.budget(customerId), categories, months,
                all.stream().limit(5).toList());
    }

    @Transactional
    public void add(Account a) {
        require(a.customerId());
        customers.lock(a.customerId());
        if (money.accounts(a.customerId()).size() >= MAX_ACCOUNTS) {
            throw ApiException.conflict("자산은 %d개까지 등록할 수 있습니다.".formatted(MAX_ACCOUNTS));
        }
        requireUniqueName(a);
        money.insert(a);
    }

    @Transactional
    public void edit(Account a) {
        require(a.customerId());
        customers.lock(a.customerId());
        requireUniqueName(a);
        Account old = own(a.customerId(), a.id());
        if (old.bankCode() != null) {
            throw ApiException.conflict("은행에서 불러온 자산은 고칠 수 없습니다. 연결을 끊으면 직접 고칠 수 있습니다.");
        }
        replace(old, a);
    }

    /** 자산을 새 값으로 바꾸고, 잔액이 달라졌으면 기록을 남긴다. */
    @Transactional
    public void replace(Account old, Account a) {
        money.update(a);
        if (old.balance() != a.balance()) {
            money.insertChange(a.id(), simulation.now(), old.balance(), a.balance());
        }
    }

    /** 잔액을 고친 기록. 최근 것부터 10개. */
    public List<Account.Change> changes(long customerId, long id) {
        return money.changes(own(customerId, id).id());
    }

    public void delete(long customerId, long id) {
        if (money.delete(customerId, id) == 0) {
            throw ApiException.notFound("자산을 찾을 수 없습니다.");
        }
    }

    @Transactional
    public void setBudget(long customerId, long amount) {
        require(customerId);
        customers.lock(customerId);
        if (money.updateBudget(customerId, amount) == 0) {
            money.insertBudget(customerId, amount);
        }
    }

    private static Map<YearMonth, Long> byMonth(List<Entry> list, Entry.Kind kind) {
        return list.stream().filter(e -> e.kind() == kind)
                .collect(Collectors.groupingBy(e -> YearMonth.from(e.at()), Collectors.summingLong(Entry::amount)));
    }

    private Account own(long customerId, long id) {
        return money.accounts(customerId).stream().filter(a -> a.id() == id).findFirst()
                .orElseThrow(() -> ApiException.notFound("자산을 찾을 수 없습니다."));
    }

    private void requireUniqueName(Account a) {
        if (money.accounts(a.customerId()).stream().anyMatch(x -> x.id() != a.id() && x.name().equals(a.name()))) {
            throw ApiException.conflict("같은 이름의 자산이 이미 있습니다.");
        }
    }

    private void require(long customerId) {
        if (customers.find(customerId) == null) {
            throw ApiException.notFound("고객을 찾을 수 없습니다.");
        }
    }
}
