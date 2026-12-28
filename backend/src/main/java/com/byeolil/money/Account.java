package com.byeolil.money;

public record Account(long id, long customerId, Type type, String name, long balance) {

    public enum Type { CHECKING, SAVING, INVEST, LOAN }
}
