package com.byeolil.domain;

import java.time.LocalDate;

public record Detection(long customerId, LocalDate baseDate, String method, String code, double score, String reason) {
}
