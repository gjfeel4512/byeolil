package com.byeolil.money;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 기관, 연 금리(%), 만기일은 비어 있을 수 있다. bankCode, bankKey, syncedAt은 은행에서 불러온 자산에만 있다. */
public record Account(long id, long customerId, Type type, String name, long balance, String institution,
                      BigDecimal rate, LocalDate maturesOn, String bankCode, String bankKey, LocalDateTime syncedAt) {

    public enum Type { CHECKING, SAVING, INVEST, LOAN }

    /** 사용자가 직접 적은 자산 */
    public static Account manual(long id, long customerId, Type type, String name, long balance, String institution,
                                 BigDecimal rate, LocalDate maturesOn) {
        return new Account(id, customerId, type, name, balance, institution, rate, maturesOn, null, null, null);
    }

    /** 잔액을 고친 기록 */
    public record Change(LocalDateTime at, long before, long after) {
    }
}
