package com.byeolil.card;

/** 두 사람이 연결된 가상 카드. FAMILY는 owner가 부모, partner가 자녀다. */
public record SharedCard(long id, Kind kind, long ownerId, long partnerId, Status status, boolean suspended,
                         Long monthlyLimit) {

    public enum Kind { FAMILY, COUPLE }

    public enum Status { PENDING, ACTIVE, ENDED }

    boolean has(long customerId) {
        return ownerId == customerId || partnerId == customerId;
    }

    long other(long customerId) {
        return ownerId == customerId ? partnerId : ownerId;
    }
}
