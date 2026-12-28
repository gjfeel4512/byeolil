package com.byeolil.domain;

/** monitored가 거짓이면 안부 확인 대상이 아니다. */
public record Customer(long id, String name, int birthYear, String region, String phone, boolean monitored) {
}
