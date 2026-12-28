package com.byeolil.service;

import com.byeolil.domain.AppState;
import com.byeolil.domain.BatchRun;
import com.byeolil.mapper.CardMapper;
import com.byeolil.mapper.CaseMapper;
import com.byeolil.mapper.DetectionMapper;
import com.byeolil.mapper.SystemMapper;
import com.byeolil.web.ApiException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 시연용 가상 시계. D일 배치는 D+1일 아침 8시에 돈다.
 * 실서비스라면 이 클래스 대신 스케줄러가 escalateOverdue / dispatch / runDay를 호출한다.
 */
@Service
public class SimulationService {

    private static final LocalTime BATCH_TIME = LocalTime.of(8, 0);
    private final SystemMapper system;
    private final CaseMapper caseMapper;
    private final CardMapper cards;
    private final DetectionMapper detections;
    private final CaseService cases;
    private final NotificationDispatcher dispatcher;
    private final DailyBatch batch;
    private final TransactionTemplate tx;

    public SimulationService(SystemMapper system, CaseMapper caseMapper, CardMapper cards, DetectionMapper detections, CaseService cases,
                             NotificationDispatcher dispatcher, DailyBatch batch, TransactionTemplate tx) {
        this.system = system;
        this.caseMapper = caseMapper;
        this.cards = cards;
        this.detections = detections;
        this.cases = cases;
        this.dispatcher = dispatcher;
        this.batch = batch;
        this.tx = tx;
    }

    public AppState state() {
        AppState s = system.state();
        if (s == null) {
            throw ApiException.conflict("데이터가 아직 없습니다. ml/load_data.py를 먼저 실행하세요.");
        }
        return s;
    }

    public LocalDateTime now() {
        return state().clockNow();
    }

    /** 다음에 처리할 배치 날짜. */
    public LocalDate nextBatchDate() {
        BatchRun last = system.lastBatch();
        return last == null ? state().evalEnd().plusDays(1) : last.baseDate().plusDays(1);
    }

    public synchronized BatchRun nextDay() {
        LocalDate day = nextBatchDate();
        if (day.isAfter(state().dataEnd())) {
            throw ApiException.conflict("가상 데이터의 마지막 날입니다. 처음부터 다시 시작해 주세요.");
        }
        tickTo(batchTime(day));
        BatchRun run = batch.runDay(day, now());
        dispatcher.dispatch(now());
        return run;
    }

    /** 다음 배치 시각을 넘지 않는 범위에서 시간을 흘린다. */
    public synchronized void advance(int hours) {
        LocalDateTime target = now().plusHours(hours);
        LocalDate day = nextBatchDate();
        if (!day.isAfter(state().dataEnd()) && target.isAfter(batchTime(day))) {
            throw ApiException.conflict("다음 날 배치 시각을 넘어갑니다. '다음 날로'를 눌러 주세요.");
        }
        tickTo(target);
    }

    public synchronized void reset() {
        AppState s = state();
        tx.executeWithoutResult(t -> {
            caseMapper.deleteNotifications();
            caseMapper.deleteEvents();
            caseMapper.deleteCases();
            LocalDate from = s.evalEnd().plusDays(1);
            detections.deleteRange("RULE", from, s.dataEnd());
            system.deleteBatchFrom(from);
            LocalDateTime start = batchTime(s.evalEnd());
            // 시연하면서 한 결제를 지운다. 남겨 두면 되돌린 시계에서 '미래의 결제'가 된다
            cards.deletePaymentsFrom(start);
            cards.deleteEventsFrom(start);
            system.setClock(start);
        });
    }

    public static LocalDateTime batchTime(LocalDate day) {
        return day.plusDays(1).atTime(BATCH_TIME);
    }

    private void tickTo(LocalDateTime target) {
        LocalDateTime t = now();
        while (t.isBefore(target)) {
            t = t.plusHours(1).isAfter(target) ? target : t.plusHours(1);
            system.setClock(t);
            cases.escalateOverdue(t);
            dispatcher.dispatch(t);
        }
    }
}
