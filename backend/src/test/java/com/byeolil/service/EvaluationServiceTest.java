package com.byeolil.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.byeolil.domain.Customer;
import com.byeolil.domain.Detection;
import com.byeolil.domain.Label;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class EvaluationServiceTest {

    @Test
    void 손으로_계산한_값과_같다() {
        LocalDate d = LocalDate.of(2026, 10, 1);
        var labels = List.of(new Label(1, "STOP", d.plusDays(1), d.plusDays(4)), new Label(2, "SPIKE", d, d));
        // 고객1: 정답 4일 중 뒤 2일만 감지, 정답 아닌 날 1번 오탐. 고객2: 놓침
        var found = List.of(2, 0, 4, 3).stream().filter(i -> i != 2)
                .map(i -> new Detection(1, d.plusDays(i), "RULE", "GAP", 1, "")).toList();
        var s = EvaluationService.score("RULE", found, labels,
                List.of(new Customer(1, "", 0, "", "", true), new Customer(2, "", 0, "", "", true)), d, d.plusDays(9));
        assertThat(List.of(s.tp(), s.fp(), s.fn())).containsExactly(2, 1, 3);
        assertThat(s.precision()).isEqualTo(2 / 3.0);
        assertThat(s.recall()).isEqualTo(0.4);
        assertThat(s.episodesDetected()).isEqualTo(1);
        assertThat(s.avgDelayDays()).isEqualTo(2);
        assertThat(s.falseAlertsPer30Days()).isEqualTo(1.5);
    }
}
