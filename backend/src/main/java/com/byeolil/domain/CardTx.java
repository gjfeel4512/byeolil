package com.byeolil.domain;

import java.time.LocalDateTime;

public record CardTx(String externalId, long customerId, LocalDateTime occurredAt, long amount,
                     String category, String merchant) {
}
