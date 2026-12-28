package com.byeolil.service;

import com.byeolil.domain.AppState;
import com.byeolil.domain.Customer;
import com.byeolil.domain.Detection;
import com.byeolil.domain.Label;
import com.byeolil.mapper.CustomerMapper;
import com.byeolil.mapper.DetectionMapper;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.stereotype.Service;

/** 정답 라벨과 비교해 탐지 방식별 성능을 계산한다. 단위는 고객×날짜와 이상 구간 두 가지다. */
@Service
public class EvaluationService {

    public record TypeRecall(int detected, int total) {
    }

    public record Score(String method, int tp, int fp, int fn, double precision, double recall, double f1,
                        int episodes, int episodesDetected, double avgDelayDays, double falseAlertsPer30Days,
                        Map<String, TypeRecall> byType) {
    }

    private record Key(long customerId, LocalDate date) {
    }

    private final CustomerMapper customers;
    private final DetectionMapper detections;
    private final SimulationService simulation;

    public EvaluationService(CustomerMapper customers, DetectionMapper detections, SimulationService simulation) {
        this.customers = customers;
        this.detections = detections;
        this.simulation = simulation;
    }

    public List<Score> evaluate() {
        AppState s = simulation.state();
        List<Label> labels = detections.labels();
        List<Customer> all = customers.findAll();
        return List.of("RULE", "ML").stream().map(m ->
                score(m, detections.find(m, s.evalStart(), s.evalEnd()), labels, all, s.evalStart(), s.evalEnd()))
                .toList();
    }

    static Score score(String method, List<Detection> found, List<Label> labels, List<Customer> all,
                       LocalDate from, LocalDate to) {
        Set<Key> alerts = new HashSet<>();
        found.forEach(d -> alerts.add(new Key(d.customerId(), d.baseDate())));
        int tp = 0;
        int fp = 0;
        int fn = 0;
        for (Customer c : all) {
            for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
                LocalDate day = d;
                boolean truth = labels.stream().anyMatch(l -> l.covers(c.id(), day));
                boolean alert = alerts.contains(new Key(c.id(), d));
                if (truth && alert) {
                    tp++;
                } else if (alert) {
                    fp++;
                } else if (truth) {
                    fn++;
                }
            }
        }
        int hit = 0;
        long delay = 0;
        Map<String, TypeRecall> byType = new TreeMap<>();
        for (Label l : labels) {
            LocalDate first = l.startDate();
            while (!first.isAfter(l.endDate()) && !alerts.contains(new Key(l.customerId(), first))) {
                first = first.plusDays(1);
            }
            boolean detected = !first.isAfter(l.endDate());
            if (detected) {
                hit++;
                delay += ChronoUnit.DAYS.between(l.startDate(), first);
            }
            byType.merge(l.type(), new TypeRecall(detected ? 1 : 0, 1),
                    (a, b) -> new TypeRecall(a.detected() + b.detected(), a.total() + b.total()));
        }
        double precision = ratio(tp, tp + fp);
        double recall = ratio(tp, tp + fn);
        double customerDays = all.size() * (double) (ChronoUnit.DAYS.between(from, to) + 1);
        return new Score(method, tp, fp, fn, precision, recall,
                precision + recall == 0 ? 0 : 2 * precision * recall / (precision + recall),
                labels.size(), hit, ratio(delay, hit), customerDays == 0 ? 0 : fp * 30 / customerDays, byType);
    }

    private static double ratio(double a, double b) {
        return b == 0 ? 0 : a / b;
    }
}
