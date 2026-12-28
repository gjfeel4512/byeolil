package com.byeolil.money;

import com.byeolil.mapper.CustomerMapper;
import com.byeolil.mapper.LedgerMapper;
import com.byeolil.service.SimulationService;
import com.byeolil.web.ApiException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import org.springframework.stereotype.Service;

/** 달력에 보이는 지출과 수입. 아직 오지 않은 시각의 내역은 돌려주지 않는다. */
@Service
public class LedgerService {

    public record Month(YearMonth month, LocalDate today, long expense, long income, List<Entry> entries) {
    }

    private final LedgerMapper ledger;
    private final CustomerMapper customers;
    private final SimulationService simulation;

    public LedgerService(LedgerMapper ledger, CustomerMapper customers, SimulationService simulation) {
        this.ledger = ledger;
        this.customers = customers;
        this.simulation = simulation;
    }

    /** from 이상 to 미만이면서 지금까지의 내역. 최근 것이 먼저 온다. */
    public List<Entry> between(long customerId, LocalDateTime from, LocalDateTime to) {
        LocalDateTime limit = simulation.now().plusNanos(1000);
        return ledger.between(customerId, from, to.isBefore(limit) ? to : limit);
    }

    public Month month(long customerId, YearMonth requested) {
        require(customerId);
        LocalDate today = simulation.now().toLocalDate();
        YearMonth month = requested == null ? YearMonth.from(today) : requested;
        List<Entry> entries = between(customerId, month.atDay(1).atStartOfDay(),
                month.plusMonths(1).atDay(1).atStartOfDay());
        return new Month(month, today, sum(entries, Entry.Kind.EXPENSE), sum(entries, Entry.Kind.INCOME), entries);
    }

    public void add(long customerId, Entry e) {
        require(customerId);
        ledger.insert(customerId, pastDate(e), e);
    }

    public void edit(long customerId, Entry e) {
        if (ledger.update(customerId, pastDate(e), e) == 0) {
            throw ApiException.notFound("내역을 찾을 수 없습니다.");
        }
    }

    public void delete(long customerId, long id) {
        if (ledger.delete(customerId, id) == 0) {
            throw ApiException.notFound("내역을 찾을 수 없습니다.");
        }
    }

    public void note(long customerId, long cardTxId, String category, String memo) {
        if (ledger.ownsCard(customerId, cardTxId) == 0) {
            throw ApiException.notFound("결제를 찾을 수 없습니다.");
        }
        ledger.saveNote(cardTxId, category, memo);
    }

    static long sum(List<Entry> entries, Entry.Kind kind) {
        return entries.stream().filter(e -> e.kind() == kind).mapToLong(Entry::amount).sum();
    }

    private LocalDate pastDate(Entry e) {
        LocalDate date = e.at().toLocalDate();
        if (date.isAfter(simulation.now().toLocalDate())) {
            throw ApiException.conflict("오늘까지의 날짜만 적을 수 있습니다.");
        }
        return date;
    }

    private void require(long customerId) {
        if (customers.find(customerId) == null) {
            throw ApiException.notFound("고객을 찾을 수 없습니다.");
        }
    }
}
