package com.byeolil.service;

import com.byeolil.domain.CardTx;
import com.byeolil.domain.Detection;
import com.byeolil.domain.RuleCode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 고객 한 명의 과거 소비와 비교해 기준일이 평소와 다른지 판단한다.
 * DB를 모르는 순수 계산이라 단위 테스트로 검증한다. 기준일 이후의 거래는 보지 않는다.
 */
@Component
public class RuleEngine {

    public static final int HISTORY_DAYS = 90;
    static final int MIN_HISTORY_DAYS = 28;
    static final int MIN_GAP_DAYS = 3;
    static final double DROP_RATIO = 0.35;
    static final long SPIKE_MIN = 300_000;

    /** @param days 마지막 결제 후 지난 날, @param threshold 이 날수 이상이면 이상으로 본다 */
    public record GapStatus(int days, int threshold) {
        public boolean abnormal() {
            return days >= threshold;
        }
    }

    /** 이력이 부족하면 null. */
    public GapStatus gap(List<CardTx> txs, LocalDate baseDate) {
        List<LocalDate> active = window(txs, baseDate).stream()
                .map(t -> t.occurredAt().toLocalDate()).distinct().sorted().toList();
        if (active.size() < 5 || ChronoUnit.DAYS.between(active.get(0), baseDate) < MIN_HISTORY_DAYS) {
            return null;
        }
        List<Long> gaps = new ArrayList<>();
        for (int i = 1; i < active.size(); i++) {
            gaps.add(ChronoUnit.DAYS.between(active.get(i - 1), active.get(i)));
        }
        int now = (int) ChronoUnit.DAYS.between(active.get(active.size() - 1), baseDate);
        return new GapStatus(now, (int) Math.max(MIN_GAP_DAYS, p95(gaps) + 1));
    }

    public List<Detection> evaluate(long customerId, List<CardTx> txs, LocalDate baseDate) {
        GapStatus gap = gap(txs, baseDate);
        if (gap == null) {
            return List.of();
        }
        List<CardTx> window = window(txs, baseDate);
        List<Detection> found = new ArrayList<>();

        LocalDate weekStart = baseDate.minusDays(6);
        List<CardTx> before = window.stream().filter(t -> t.occurredAt().toLocalDate().isBefore(weekStart)).toList();
        long recent = window.size() - before.size();
        long beforeDays = before.isEmpty() ? 0
                : ChronoUnit.DAYS.between(before.get(0).occurredAt().toLocalDate(), weekStart);
        double weekly = beforeDays == 0 ? 0 : before.size() * 7.0 / beforeDays;

        if (gap.abnormal()) {
            found.add(rule(customerId, baseDate, RuleCode.GAP,
                    "%d일째 결제가 없어요 (평소 기준 %d일)".formatted(gap.days(), gap.threshold())));
        } else if (weekly >= 5 && recent <= weekly * DROP_RATIO) {
            found.add(rule(customerId, baseDate, RuleCode.DROP,
                    "최근 7일 결제가 %d건으로 줄었어요 (평소 주 %.0f건)".formatted(recent, weekly)));
        }

        List<CardTx> today = window.stream().filter(t -> t.occurredAt().toLocalDate().equals(baseDate)).toList();
        List<CardTx> past = window.stream().filter(t -> t.occurredAt().toLocalDate().isBefore(baseDate)).toList();
        long night = today.stream().filter(RuleEngine::isNight).count();
        double pastNight = past.stream().filter(RuleEngine::isNight).count() / (double) Math.max(1, past.size());
        if (night >= 2 && pastNight < 0.05) {
            found.add(rule(customerId, baseDate, RuleCode.NIGHT, "평소 없던 심야 결제가 %d건 있어요".formatted(night)));
        }
        long max = today.stream().mapToLong(CardTx::amount).max().orElse(0);
        if (max >= SPIKE_MIN && max >= 5 * p95(past.stream().map(CardTx::amount).toList())) {
            found.add(rule(customerId, baseDate, RuleCode.SPIKE, "평소보다 큰 결제 %,d원이 있어요".formatted(max)));
        }
        return found;
    }

    private static List<CardTx> window(List<CardTx> txs, LocalDate baseDate) {
        LocalDate from = baseDate.minusDays(HISTORY_DAYS);
        return txs.stream().filter(t -> {
            LocalDate d = t.occurredAt().toLocalDate();
            return !d.isBefore(from) && !d.isAfter(baseDate);
        }).toList();
    }

    private static boolean isNight(CardTx t) {
        return t.occurredAt().getHour() < 5;
    }

    private static long p95(List<Long> values) {
        if (values.isEmpty()) {
            return 0;
        }
        List<Long> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        return sorted.get((int) Math.ceil(sorted.size() * 0.95) - 1);
    }

    private static Detection rule(long customerId, LocalDate date, RuleCode code, String reason) {
        return new Detection(customerId, date, "RULE", code.name(), 1.0, reason);
    }
}
