package com.byeolil.service;

import com.byeolil.domain.BatchRun;
import com.byeolil.domain.CardTx;
import com.byeolil.domain.Customer;
import com.byeolil.domain.Detection;
import com.byeolil.mapper.CustomerMapper;
import com.byeolil.mapper.DetectionMapper;
import com.byeolil.mapper.SystemMapper;
import com.byeolil.mapper.TxMapper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** 하루치 집계 → 규칙 탐지 → 확인 요청. 같은 날짜로 다시 돌려도 결과가 늘어나지 않는다. */
@Service
public class DailyBatch {

    private static final Logger log = LoggerFactory.getLogger(DailyBatch.class);
    private final CustomerMapper customers;
    private final TxMapper txs;
    private final DetectionMapper detections;
    private final SystemMapper system;
    private final RuleEngine rules;
    private final CaseService cases;
    private final TransactionTemplate tx;

    public DailyBatch(CustomerMapper customers, TxMapper txs, DetectionMapper detections, SystemMapper system,
                      RuleEngine rules, CaseService cases, TransactionTemplate tx) {
        this.customers = customers;
        this.txs = txs;
        this.detections = detections;
        this.system = system;
        this.rules = rules;
        this.cases = cases;
        this.tx = tx;
    }

    /** 운영 경로. 고객마다 트랜잭션을 나눠 한 명이 실패해도 나머지는 처리한다. */
    public BatchRun runDay(LocalDate day, LocalDateTime now) {
        aggregate(day, day);
        int failures = 0;
        int detected = 0;
        int opened = 0;
        List<Customer> all = customers.findAll();
        for (Customer c : all) {
            try {
                int[] r = tx.execute(s -> {
                    List<Detection> found = rules.evaluate(c.id(), history(c.id(), day, day), day);
                    detections.deleteForCustomer("RULE", c.id(), day, day);
                    found.forEach(detections::insert);
                    return new int[] {found.size(), cases.openFrom(found, now) ? 1 : 0};
                });
                detected += r[0];
                opened += r[1];
            } catch (RuntimeException e) {
                failures++;
                log.error("배치 실패 customerId={} day={}", c.id(), day, e);
            }
        }
        BatchRun run = new BatchRun(day, failures == 0 ? "DONE" : "PARTIAL", all.size(), failures, detected, opened);
        tx.executeWithoutResult(s -> {
            system.deleteBatch(day);
            system.insertBatch(run);
        });
        return run;
    }

    /** 과거 구간의 집계와 탐지만 채운다. 확인 요청은 만들지 않는다. */
    public int backfill(LocalDate aggregateFrom, LocalDate from, LocalDate to) {
        aggregate(aggregateFrom, to);
        int total = 0;
        for (Customer c : customers.findAll()) {
            List<CardTx> history = history(c.id(), from, to);
            total += tx.execute(s -> {
                detections.deleteForCustomer("RULE", c.id(), from, to);
                int n = 0;
                for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
                    List<Detection> found = rules.evaluate(c.id(), history, d);
                    found.forEach(detections::insert);
                    n += found.size();
                }
                return n;
            });
        }
        return total;
    }

    private void aggregate(LocalDate from, LocalDate to) {
        tx.executeWithoutResult(s -> {
            txs.deleteDaily(from, to);
            txs.aggregateDaily(from.atStartOfDay(), to.plusDays(1).atStartOfDay());
        });
    }

    private List<CardTx> history(long customerId, LocalDate from, LocalDate to) {
        return txs.findBetween(customerId, from.minusDays(RuleEngine.HISTORY_DAYS).atStartOfDay(),
                to.plusDays(1).atStartOfDay());
    }
}
