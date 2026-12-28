package com.byeolil.domain;

import java.time.LocalDateTime;

public record Notification(long id, long caseId, String idemKey, String recipient, String phone, String body,
                           String status, int attempts, LocalDateTime nextAttemptAt, LocalDateTime sentAt,
                           String lastError) {
}
