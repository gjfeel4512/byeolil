package com.byeolil.domain;

import java.time.LocalDate;

public record DailySpend(LocalDate spendDate, int txCount, long amount) {
}
