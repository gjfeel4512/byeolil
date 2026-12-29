package com.byeolil.bank;

import com.byeolil.bank.BankApi.Bank;
import com.byeolil.bank.BankApi.Product;
import com.byeolil.mapper.CustomerMapper;
import com.byeolil.mapper.MoneyMapper;
import com.byeolil.money.Account;
import com.byeolil.money.MoneyService;
import com.byeolil.service.SimulationService;
import com.byeolil.web.ApiException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 은행 연결. 사용자가 고른 상품만 자산으로 가져오고, 연결을 끊어도 자산은 직접 적은 것으로 남는다. */
@Service
public class BankService {

    /** linked는 가져온 상품 수, syncedAt은 마지막으로 조회한 때 */
    public record Status(String code, String name, int linked, LocalDateTime syncedAt) {
    }

    public record Found(Product product, boolean linked) {
    }

    private final BankApi api;
    private final MoneyMapper money;
    private final MoneyService service;
    private final CustomerMapper customers;
    private final SimulationService simulation;

    public BankService(BankApi api, MoneyMapper money, MoneyService service, CustomerMapper customers,
                       SimulationService simulation) {
        this.api = api;
        this.money = money;
        this.service = service;
        this.customers = customers;
        this.simulation = simulation;
    }

    public List<Status> banks(long customerId) {
        List<Account> accounts = money.accounts(customerId);
        return api.banks().stream().map(b -> {
            List<Account> mine = of(accounts, b.code());
            return new Status(b.code(), b.name(), mine.size(),
                    mine.stream().map(Account::syncedAt).filter(Objects::nonNull).max(LocalDateTime::compareTo).orElse(null));
        }).toList();
    }

    public List<Found> find(long customerId, String code) {
        bank(code);
        Set<String> linked = of(money.accounts(customerId), code).stream().map(Account::bankKey).collect(Collectors.toSet());
        return products(customerId, code).stream().map(p -> new Found(p, linked.contains(p.key()))).toList();
    }

    @Transactional
    public void link(long customerId, String code, Set<String> keys) {
        Bank bank = bank(code);
        customers.lock(customerId);
        Set<String> linked = of(money.accounts(customerId), code).stream().map(Account::bankKey).collect(Collectors.toSet());
        Map<String, Product> products = products(customerId, code).stream()
                .collect(Collectors.toMap(Product::key, Function.identity()));
        LocalDateTime now = simulation.now();
        for (String key : keys) {
            Product p = products.get(key);
            if (p == null || !p.available()) {
                throw ApiException.conflict("조회할 수 없는 상품입니다. 직접 입력해 주세요.");
            }
            if (!linked.contains(key)) {
                service.add(new Account(0, customerId, p.type(), p.name(), p.balance(), bank.name(), p.rate(),
                        p.maturesOn(), code, key, now));
            }
        }
    }

    /** 가져온 상품의 잔액과 금리를 다시 읽는다. 은행에서 사라진 상품은 마지막 값을 그대로 둔다. */
    @Transactional
    public void sync(long customerId, String code) {
        bank(code);
        customers.lock(customerId);
        List<Account> mine = linked(customerId, code);
        Map<String, Product> products = new HashMap<>();
        products(customerId, code).stream().filter(Product::available).forEach(p -> products.put(p.key(), p));
        LocalDateTime now = simulation.now();
        for (Account a : mine) {
            Product p = products.get(a.bankKey());
            if (p != null) {
                service.replace(a, new Account(a.id(), customerId, p.type(), a.name(), p.balance(), a.institution(),
                        p.rate(), p.maturesOn(), code, a.bankKey(), now));
            }
        }
    }

    @Transactional
    public void unlink(long customerId, String code) {
        bank(code);
        customers.lock(customerId);
        linked(customerId, code);
        money.unlink(customerId, code);
    }

    private List<Account> linked(long customerId, String code) {
        List<Account> mine = of(money.accounts(customerId), code);
        if (mine.isEmpty()) {
            throw ApiException.notFound("연결된 상품이 없습니다.");
        }
        return mine;
    }

    private List<Product> products(long customerId, String code) {
        return api.products(code, customerId, simulation.now().toLocalDate());
    }

    private Bank bank(String code) {
        return api.banks().stream().filter(b -> b.code().equals(code)).findFirst()
                .orElseThrow(() -> ApiException.notFound("은행을 찾을 수 없습니다."));
    }

    private static List<Account> of(List<Account> accounts, String code) {
        return accounts.stream().filter(a -> code.equals(a.bankCode())).toList();
    }
}
