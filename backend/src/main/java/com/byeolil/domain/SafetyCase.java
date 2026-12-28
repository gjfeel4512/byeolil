package com.byeolil.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record SafetyCase(long id, long customerId, LocalDate baseDate, RuleCode code, String reason, CaseStatus status,
                         LocalDateTime openedAt, LocalDateTime dueAt, LocalDateTime closedAt) {
}
