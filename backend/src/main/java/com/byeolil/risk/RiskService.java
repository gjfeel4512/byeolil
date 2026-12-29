package com.byeolil.risk;

import com.byeolil.mapper.RiskMapper;
import com.byeolil.money.Entry;
import com.byeolil.money.LedgerService;
import com.byeolil.service.SimulationService;
import com.byeolil.web.ApiException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/** 금융사기 위험 알림. 본인에게만 보이고, 보호자에게는 저절로 알리지 않는다. */
@Service
public class RiskService {

    public enum Status { OPEN, SAFE, SUSPECT }

    public record Alert(String key, Entry entry, List<String> reasons, String advice, Status status) {
    }

    private final RiskEngine engine;
    private final RiskMapper answers;
    private final LedgerService ledger;
    private final SimulationService simulation;

    public RiskService(RiskEngine engine, RiskMapper answers, LedgerService ledger, SimulationService simulation) {
        this.engine = engine;
        this.answers = answers;
        this.ledger = ledger;
        this.simulation = simulation;
    }

    public List<Alert> alerts(long customerId) {
        LocalDateTime now = simulation.now();
        Map<String, Status> saved = answers.find(customerId).stream()
                .collect(Collectors.toMap(RiskMapper.Answer::riskKey, RiskMapper.Answer::status));
        List<Entry> entries = ledger.between(customerId,
                now.minusDays(RiskEngine.RECENT_DAYS + RiskEngine.HISTORY_DAYS + 1L), now.plusDays(1));
        return engine.find(entries, now.toLocalDate()).stream().map(r -> {
            String key = key(r.entry());
            return new Alert(key, r.entry(), r.findings().stream().map(RiskEngine.Finding::reason).toList(),
                    r.findings().get(0).code().advice(), saved.getOrDefault(key, Status.OPEN));
        }).toList();
    }

    /** OPEN으로 되돌리면 답을 지운다. */
    public void answer(long customerId, String key, Status status) {
        if (alerts(customerId).stream().noneMatch(a -> a.key().equals(key))) {
            throw ApiException.notFound("위험 알림을 찾을 수 없습니다.");
        }
        if (status == Status.OPEN) {
            answers.delete(customerId, key);
        } else {
            answers.save(customerId, key, status);
        }
    }

    private static String key(Entry e) {
        return "%s-%s-%d-%d".formatted(e.source(), e.kind(), e.id(), e.amount());
    }
}
