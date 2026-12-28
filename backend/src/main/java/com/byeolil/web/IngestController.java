package com.byeolil.web;

import com.byeolil.domain.AppState;
import com.byeolil.domain.CardTx;
import com.byeolil.domain.Customer;
import com.byeolil.domain.Detection;
import com.byeolil.domain.Guardian;
import com.byeolil.domain.Label;
import com.byeolil.mapper.CustomerMapper;
import com.byeolil.mapper.DetectionMapper;
import com.byeolil.mapper.MoneyMapper;
import com.byeolil.mapper.SystemMapper;
import com.byeolil.mapper.TxMapper;
import com.byeolil.money.Account;
import com.byeolil.service.DailyBatch;
import com.byeolil.service.SimulationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 외부에서 데이터를 받는 입구. 같은 데이터를 다시 보내도 중복 저장하지 않는다. */
@RestController
@RequestMapping("/api/ingest")
public class IngestController {

    public record GuardianIn(String name, String relation, String phone) {
    }

    public record CustomerIn(long id, String name, int birthYear, String region, String phone,
                             List<GuardianIn> guardians) {
    }

    public record TxIn(@NotBlank(message = "externalId가 필요합니다.") String externalId,
                       @Positive(message = "customerId가 필요합니다.") long customerId,
                       @NotNull(message = "occurredAt이 필요합니다.") LocalDateTime occurredAt,
                       @Positive(message = "금액은 0보다 커야 합니다.") long amount,
                       @NotBlank(message = "category가 필요합니다.") String category,
                       @NotBlank(message = "merchant가 필요합니다.") String merchant) {
    }

    public record TxBatch(@NotEmpty(message = "거래가 비어 있습니다.")
                          @Size(max = 1000, message = "한 번에 1000건까지 받을 수 있습니다.")
                          List<@Valid TxIn> transactions) {
    }

    public record Period(LocalDate dataStart, LocalDate evalStart, LocalDate evalEnd, LocalDate dataEnd) {
    }

    public record MlScore(long customerId, LocalDate baseDate, double score) {
    }

    public record AccountIn(long customerId, Account.Type type, String name, long balance) {
    }

    public record BudgetIn(long customerId, long amount) {
    }

    public record AssetsIn(List<AccountIn> accounts, List<BudgetIn> budgets) {
    }

    private final CustomerMapper customers;
    private final MoneyMapper money;
    private final TxMapper txs;
    private final DetectionMapper detections;
    private final SystemMapper system;
    private final DailyBatch batch;
    private final SimulationService simulation;

    public IngestController(CustomerMapper customers, TxMapper txs, DetectionMapper detections, SystemMapper system,
                            DailyBatch batch, SimulationService simulation, MoneyMapper money) {
        this.money = money;
        this.customers = customers;
        this.txs = txs;
        this.detections = detections;
        this.system = system;
        this.batch = batch;
        this.simulation = simulation;
    }

    @PostMapping("/customers")
    @Transactional
    public Map<String, Integer> customers(@RequestBody List<CustomerIn> list) {
        int inserted = 0;
        for (CustomerIn c : list) {
            if (customers.insert(new Customer(c.id(), c.name(), c.birthYear(), c.region(), c.phone())) == 1) {
                c.guardians().forEach(g ->
                        customers.insertGuardian(new Guardian(0, c.id(), g.name(), g.relation(), g.phone())));
                inserted++;
            }
        }
        return Map.of("received", list.size(), "inserted", inserted);
    }

    @PostMapping("/transactions")
    @Transactional
    public Map<String, Integer> transactions(@Valid @RequestBody TxBatch body) {
        List<CardTx> list = body.transactions().stream().map(t -> new CardTx(t.externalId(), t.customerId(),
                t.occurredAt(), t.amount(), t.category(), t.merchant())).toList();
        return Map.of("received", list.size(), "inserted", txs.insertAll(list));
    }

    @PostMapping("/labels")
    @Transactional
    public void labels(@RequestBody List<Label> list) {
        list.forEach(detections::insertLabel);
    }

    /** 이미 있는 자산과 예산은 사용자가 고쳤을 수 있으므로 건드리지 않는다. */
    @PostMapping("/assets")
    @Transactional
    public Map<String, Integer> assets(@RequestBody AssetsIn in) {
        int accounts = in.accounts().stream().mapToInt(a -> money.insertIfAbsent(
                new Account(0, a.customerId(), a.type(), a.name(), a.balance()))).sum();
        int budgets = in.budgets().stream().mapToInt(b -> money.insertBudget(b.customerId(), b.amount())).sum();
        return Map.of("accounts", accounts, "budgets", budgets);
    }

    /** 적재를 마치고 과거 구간을 집계·탐지한 뒤 가상 시계를 시연 시작점에 맞춘다. */
    @PostMapping("/finish")
    public Map<String, Integer> finish(@RequestBody Period p) {
        int n = batch.backfill(p.dataStart(), p.evalStart(), p.evalEnd());
        system.deleteState();
        system.insertState(new AppState(SimulationService.batchTime(p.evalEnd()), p.evalStart(), p.evalEnd(),
                p.dataEnd()));
        simulation.reset();
        return Map.of("detections", n);
    }

    /** ML 결과는 비교용으로만 저장한다. 확인 요청이나 알림을 만들지 않는다. */
    @PostMapping("/ml-scores")
    @Transactional
    public Map<String, Integer> mlScores(@RequestBody List<MlScore> list) {
        AppState s = simulation.state();
        detections.deleteRange("ML", s.evalStart(), s.evalEnd());
        list.forEach(m -> detections.insert(new Detection(m.customerId(), m.baseDate(), "ML", "IFOREST", m.score(),
                "Isolation Forest 점수가 기준을 넘음")));
        return Map.of("inserted", list.size());
    }
}
