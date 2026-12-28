package com.byeolil.service;

import com.byeolil.ByeolilProperties;
import com.byeolil.domain.CaseEvent;
import com.byeolil.domain.CaseStatus;
import com.byeolil.domain.Customer;
import com.byeolil.domain.Detection;
import com.byeolil.domain.Guardian;
import com.byeolil.domain.RuleCode;
import com.byeolil.domain.SafetyCase;
import com.byeolil.mapper.CaseMapper;
import com.byeolil.mapper.CustomerMapper;
import com.byeolil.web.ApiException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 본인 확인 → 무응답 → 보호자 알림 흐름. 상태 변경과 알림 적재를 한 트랜잭션으로 묶는다. */
@Service
public class CaseService {

    private final CaseMapper cases;
    private final CustomerMapper customers;
    private final ByeolilProperties props;

    public CaseService(CaseMapper cases, CustomerMapper customers, ByeolilProperties props) {
        this.cases = cases;
        this.customers = customers;
        this.props = props;
    }

    /** 새로 연 경우에만 true. 진행 중이거나 최근에 같은 사유로 확인했으면 다시 묻지 않는다. */
    @Transactional
    public boolean openFrom(List<Detection> found, LocalDateTime now) {
        Detection d = found.stream()
                .filter(x -> cases.countRecent(x.customerId(), RuleCode.valueOf(x.code()), x.baseDate(),
                        now.minusDays(props.snoozeDays())) == 0)
                .min(Comparator.comparing(x -> RuleCode.valueOf(x.code()))).orElse(null);
        if (d == null) {
            return false;
        }
        LocalDateTime due = now.plusHours(props.selfCheckHours());
        if (cases.open(d.customerId(), d.baseDate(), RuleCode.valueOf(d.code()), d.reason(), now, due) == 0) {
            return false;
        }
        SafetyCase c = cases.findActive(d.customerId());
        Customer customer = customers.find(d.customerId());
        event(c, now, "이상 징후 감지: " + d.reason());
        cases.enqueue(c.id(), c.id() + ":SELF", customer.name() + " (본인)", customer.phone(),
                "[별일] %s님, 별일 없으신가요? %s. 앱에서 '별일 없어요'를 눌러 주세요."
                        .formatted(customer.name(), d.reason()), now);
        event(c, now, "본인에게 안부 확인 요청 (%d시간 안에 응답 대기)".formatted(props.selfCheckHours()));
        return true;
    }

    @Transactional
    public void confirmSafe(long caseId, LocalDateTime now) {
        SafetyCase c = require(caseId);
        if (cases.close(caseId, CaseStatus.SELF_CHECK, CaseStatus.RESOLVED_SAFE, now) == 1) {
            event(c, now, "본인이 별일 없다고 응답");
        } else if (cases.close(caseId, CaseStatus.GUARDIAN_NOTIFIED, CaseStatus.RESOLVED_SAFE, now) == 1) {
            event(c, now, "본인이 별일 없다고 응답, 보호자에게도 안내");
            notifyGuardians(c, "SAFE", "[별일] %s님이 별일 없다고 응답했습니다.", now);
        } else {
            throw ApiException.conflict("이미 종료된 확인 요청입니다.");
        }
    }

    /** 진행 중인 건이 있으면 바로 보호자 단계로 올리고, 없으면 새로 연다. */
    @Transactional
    public void requestHelp(long customerId, LocalDateTime now) {
        customers.lock(customerId);
        SafetyCase c = cases.findActive(customerId);
        if (c == null) {
            LocalDate today = now.toLocalDate();
            cases.open(customerId, today, RuleCode.HELP, "본인이 도움을 요청했어요", now, now);
            c = cases.findActive(customerId);
        }
        cases.transition(c.id(), CaseStatus.SELF_CHECK, CaseStatus.GUARDIAN_NOTIFIED);
        event(c, now, "본인이 도움을 요청, 보호자에게 즉시 알림");
        notifyGuardians(c, "HELP", "[별일] %s님이 도움을 요청했습니다. 바로 연락해 주세요.", now);
    }

    @Transactional
    public void acknowledge(long caseId, LocalDateTime now) {
        SafetyCase c = require(caseId);
        if (cases.close(caseId, CaseStatus.GUARDIAN_NOTIFIED, CaseStatus.CLOSED_BY_GUARDIAN, now) == 0) {
            throw ApiException.conflict("보호자 확인을 기다리는 상태가 아닙니다.");
        }
        event(c, now, "보호자가 안부 확인 완료");
    }

    /** 본인 응답 기한이 지난 건을 다음 단계로 넘긴다. */
    @Transactional
    public void escalateOverdue(LocalDateTime now) {
        for (SafetyCase c : cases.findOverdue(now)) {
            if (c.code().escalates()) {
                if (cases.transition(c.id(), CaseStatus.SELF_CHECK, CaseStatus.GUARDIAN_NOTIFIED) == 1) {
                    event(c, now, "본인 무응답, 보호자에게 알림");
                    // 보호자에게는 결제 내역을 보내지 않고 안부 확인이 필요하다는 사실만 알린다
                    notifyGuardians(c, "ESCALATE",
                            "[별일] %s님의 평소 활동이 확인되지 않고 응답이 없습니다. 안부를 확인해 주세요.", now);
                }
            } else if (cases.close(c.id(), CaseStatus.SELF_CHECK, CaseStatus.CLOSED_NO_RESPONSE, now) == 1) {
                event(c, now, "본인 무응답으로 종료 (소비 내용은 보호자에게 알리지 않음)");
            }
        }
    }

    private void notifyGuardians(SafetyCase c, String step, String template, LocalDateTime now) {
        String body = template.formatted(customers.find(c.customerId()).name());
        for (Guardian g : customers.guardians(c.customerId())) {
            cases.enqueue(c.id(), "%d:%s:%d".formatted(c.id(), step, g.id()),
                    "%s (%s)".formatted(g.name(), g.relation()), g.phone(), body, now);
        }
    }

    private SafetyCase require(long id) {
        SafetyCase c = cases.find(id);
        if (c == null) {
            throw ApiException.notFound("확인 요청을 찾을 수 없습니다.");
        }
        return c;
    }

    private void event(SafetyCase c, LocalDateTime now, String message) {
        cases.addEvent(new CaseEvent(c.id(), now, message));
    }
}
