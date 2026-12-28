package com.byeolil.card;

import java.time.LocalDateTime;

/** declined가 null이면 승인된 결제다. */
public record Payment(long id, long cardId, long payerId, LocalDateTime paidAt, long amount, String category,
                      String merchant, String declined, boolean settled) {
}
