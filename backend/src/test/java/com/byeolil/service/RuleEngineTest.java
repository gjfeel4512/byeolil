package com.byeolil.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.byeolil.domain.CardTx;
import com.byeolil.domain.Detection;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class RuleEngineTest {

    private static final LocalDate LAST = LocalDate.of(2026, 9, 30);
    private final RuleEngine rules = new RuleEngine();

    private static CardTx tx(LocalDate d, int hour, long amount) {
        return new CardTx(d + "-" + hour + "-" + amount, 1, d.atTime(hour, 0), amount, "마트", "가게");
    }

    /** LAST까지 60일 동안 every일마다 한 번 결제. */
    private static List<CardTx> regular(int every) {
        List<CardTx> list = new ArrayList<>();
        for (int i = 60; i >= 0; i -= every) {
            list.add(tx(LAST.minusDays(i), 12, 10_000));
        }
        return list;
    }

    private List<String> codes(List<CardTx> txs, LocalDate day) {
        return rules.evaluate(1, txs, day).stream().map(Detection::code).toList();
    }

    @Test
    void 매일_쓰던_사람은_3일_무소비부터_감지한다() {
        assertThat(codes(regular(1), LAST.plusDays(2))).isEmpty();
        assertThat(codes(regular(1), LAST.plusDays(3))).containsExactly("GAP");
    }

    @Test
    void 원래_뜸한_사람은_기준이_늦춰진다() {
        assertThat(codes(regular(5), LAST.plusDays(5))).isEmpty();
        assertThat(codes(regular(5), LAST.plusDays(6))).containsExactly("GAP");
    }

    @Test
    void 이력이_짧으면_판단하지_않는다() {
        List<CardTx> shortHistory = regular(1).stream()
                .filter(t -> t.occurredAt().toLocalDate().isAfter(LAST.minusDays(10))).toList();
        assertThat(codes(shortHistory, LAST.plusDays(8))).isEmpty();
    }

    @Test
    void 기준일_이후_거래는_보지_않는다() {
        List<CardTx> txs = regular(1);
        txs.add(tx(LAST.plusDays(4), 12, 10_000));
        assertThat(codes(txs, LAST.plusDays(3))).containsExactly("GAP");
    }

    @Test
    void 횟수가_급감하면_감지한다() {
        List<CardTx> txs = regular(1);
        txs.add(tx(LAST.plusDays(3), 12, 10_000));
        txs.add(tx(LAST.plusDays(6), 12, 10_000));
        assertThat(codes(txs, LAST.plusDays(6))).isEmpty();                // 최근 7일 3건 > 기준 2.45건
        assertThat(codes(txs, LAST.plusDays(7))).containsExactly("DROP"); // 최근 7일 2건
    }

    @Test
    void 심야와_고액_결제를_감지한다() {
        List<CardTx> txs = regular(1);
        LocalDate day = LAST.plusDays(1);
        txs.add(tx(day, 2, 9_000));
        txs.add(tx(day, 3, 900_000));
        assertThat(codes(txs, day)).containsExactly("NIGHT", "SPIKE");
    }
}
