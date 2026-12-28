package com.byeolil.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record AppState(LocalDateTime clockNow, LocalDate evalStart, LocalDate evalEnd, LocalDate dataEnd) {
}
