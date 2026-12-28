package com.byeolil.domain;

import java.time.LocalDate;

public record BatchRun(LocalDate baseDate, String status, int customers, int failures, int detections, int cases) {
}
