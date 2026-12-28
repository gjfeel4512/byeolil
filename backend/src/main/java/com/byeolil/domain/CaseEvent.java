package com.byeolil.domain;

import java.time.LocalDateTime;

public record CaseEvent(long caseId, LocalDateTime at, String message) {
}
