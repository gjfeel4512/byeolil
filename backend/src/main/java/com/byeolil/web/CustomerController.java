package com.byeolil.web;

import com.byeolil.domain.AppState;
import com.byeolil.domain.CardTx;
import com.byeolil.domain.CaseEvent;
import com.byeolil.domain.Customer;
import com.byeolil.domain.DailySpend;
import com.byeolil.domain.Guardian;
import com.byeolil.domain.Notification;
import com.byeolil.domain.SafetyCase;
import com.byeolil.mapper.CaseMapper;
import com.byeolil.mapper.CustomerMapper;
import com.byeolil.mapper.TxMapper;
import com.byeolil.service.CaseService;
import com.byeolil.service.NotificationDispatcher;
import com.byeolil.service.RuleEngine;
import com.byeolil.service.SimulationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class CustomerController {

    private static final int CHART_DAYS = 30;

    public record Summary(Customer customer, LocalDateTime now, RuleEngine.GapStatus gap, LocalDate chartFrom,
                          LocalDate chartTo, List<DailySpend> daily, List<CardTx> recent, SafetyCase activeCase) {
    }

    public record CaseDetail(SafetyCase info, List<CaseEvent> events, List<Notification> notifications) {
    }

    public record GuardianForm(
            @NotBlank(message = "이름을 입력해 주세요.") @Size(max = 50, message = "이름이 너무 깁니다.") String name,
            @NotBlank(message = "관계를 입력해 주세요.") @Size(max = 20, message = "관계가 너무 깁니다.") String relation,
            @NotBlank(message = "전화번호를 입력해 주세요.")
            @Pattern(regexp = "01[016789]-\\d{3,4}-\\d{4}", message = "전화번호는 010-0000-0000 형식으로 입력해 주세요.")
            String phone) {
    }

    private final CustomerMapper customers;
    private final TxMapper txs;
    private final CaseMapper cases;
    private final CaseService caseService;
    private final NotificationDispatcher dispatcher;
    private final RuleEngine rules;
    private final SimulationService simulation;

    public CustomerController(CustomerMapper customers, TxMapper txs, CaseMapper cases, CaseService caseService,
                              NotificationDispatcher dispatcher, RuleEngine rules, SimulationService simulation) {
        this.customers = customers;
        this.txs = txs;
        this.cases = cases;
        this.caseService = caseService;
        this.dispatcher = dispatcher;
        this.rules = rules;
        this.simulation = simulation;
    }

    @GetMapping("/customers")
    public List<Customer> list() {
        return customers.findAll();
    }

    @GetMapping("/customers/{id}/summary")
    public Summary summary(@PathVariable long id) {
        Customer c = require(id);
        AppState s = simulation.state();
        LocalDate today = s.clockNow().toLocalDate();
        LocalDate chartTo = simulation.nextBatchDate().minusDays(1);
        LocalDate chartFrom = chartTo.minusDays(CHART_DAYS - 1);
        List<CardTx> history = txs.findBetween(id, today.minusDays(RuleEngine.HISTORY_DAYS).atStartOfDay(),
                s.clockNow().plusNanos(1));
        // 오늘 결제가 아직 없으면 어제까지를 기준으로 센다. 아침마다 하루씩 부풀려 보이지 않게 하기 위함이다.
        boolean paidToday = history.stream().anyMatch(t -> t.occurredAt().toLocalDate().equals(today));
        return new Summary(c, s.clockNow(), rules.gap(history, paidToday ? today : today.minusDays(1)), chartFrom, chartTo,
                txs.daily(id, chartFrom, chartTo), txs.recent(id, s.clockNow(), 10), cases.findActive(id));
    }

    @GetMapping("/customers/{id}/cases")
    public List<CaseDetail> cases(@PathVariable long id) {
        require(id);
        return cases.findByCustomer(id).stream()
                .map(c -> new CaseDetail(c, cases.events(c.id()), cases.notifications(c.id()))).toList();
    }

    @PostMapping("/customers/{id}/help")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void help(@PathVariable long id) {
        require(id);
        caseService.requestHelp(id, simulation.now());
        dispatcher.dispatch(simulation.now());
    }

    @PostMapping("/customers/{customerId}/cases/{id}/safe")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void safe(@PathVariable long customerId, @PathVariable long id) {
        requireOwn(customerId, id);
        caseService.confirmSafe(id, simulation.now());
        dispatcher.dispatch(simulation.now());
    }

    @PostMapping("/customers/{customerId}/cases/{id}/ack")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void acknowledge(@PathVariable long customerId, @PathVariable long id) {
        requireOwn(customerId, id);
        caseService.acknowledge(id, simulation.now());
    }

    @GetMapping("/customers/{id}/guardians")
    public List<Guardian> guardians(@PathVariable long id) {
        require(id);
        return customers.guardians(id);
    }

    @PostMapping("/customers/{id}/guardians")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public void addGuardian(@PathVariable long id, @Valid @RequestBody GuardianForm f) {
        require(id);
        customers.lock(id);
        if (customers.guardians(id).size() >= 5) {
            throw ApiException.conflict("보호자는 5명까지 등록할 수 있습니다.");
        }
        customers.insertGuardian(new Guardian(0, id, f.name().strip(), f.relation().strip(), f.phone()));
    }

    @PutMapping("/customers/{id}/guardians/{guardianId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void editGuardian(@PathVariable long id, @PathVariable long guardianId, @Valid @RequestBody GuardianForm f) {
        Guardian g = new Guardian(guardianId, id, f.name().strip(), f.relation().strip(), f.phone());
        if (customers.updateGuardian(g) == 0) {
            throw ApiException.notFound("보호자를 찾을 수 없습니다.");
        }
    }

    @DeleteMapping("/customers/{id}/guardians/{guardianId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void deleteGuardian(@PathVariable long id, @PathVariable long guardianId) {
        require(id);
        customers.lock(id);
        List<Guardian> all = customers.guardians(id);
        if (all.stream().noneMatch(g -> g.id() == guardianId)) {
            throw ApiException.notFound("보호자를 찾을 수 없습니다.");
        }
        if (all.size() == 1) {
            throw ApiException.conflict("보호자는 최소 1명이 있어야 합니다.");
        }
        customers.deleteGuardian(id, guardianId);
    }

    private void requireOwn(long customerId, long caseId) {
        SafetyCase c = cases.find(caseId);
        if (c == null || c.customerId() != customerId) {
            throw ApiException.notFound("확인 요청을 찾을 수 없습니다.");
        }
    }

    private Customer require(long id) {
        Customer c = customers.find(id);
        if (c == null) {
            throw ApiException.notFound("고객을 찾을 수 없습니다.");
        }
        return c;
    }
}
