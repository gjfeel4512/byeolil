package com.byeolil.domain;

import java.time.LocalDate;

public record Label(long customerId, String type, LocalDate startDate, LocalDate endDate) {

    public boolean covers(long customer, LocalDate date) {
        return customerId == customer && !date.isBefore(startDate) && !date.isAfter(endDate);
    }
}
