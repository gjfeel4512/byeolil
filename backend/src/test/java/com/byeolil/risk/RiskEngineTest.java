package com.byeolil.risk;

import static org.assertj.core.api.Assertions.assertThat;

import com.byeolil.money.Entry;
import com.byeolil.money.Entry.Kind;
import com.byeolil.money.Entry.Source;
import com.byeolil.risk.RiskEngine.Code;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RiskEngineTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 28);
    private final List<Entry> entries = new ArrayList<>();
    private long id;

    @BeforeEach
    void usual() {
        for (int i = 1; i <= 60; i++) {
            add(Source.CARD, Kind.EXPENSE, TODAY.minusDays(i).atTime(12, 0), 20_000, "마트", "가게");
        }
    }

    private void add(Source s, Kind k, LocalDateTime at, long amount, String category, String title) {
        entries.add(new Entry(s, ++id, k, at, amount, category, title, null));
    }

    private void manual(Kind k, int daysAgo, long amount, String category, String title) {
        add(Source.MANUAL, k, TODAY.minusDays(daysAgo).atStartOfDay(), amount, category, title);
    }

    private List<List<Code>> codes() {
        entries.sort(Comparator.comparing(Entry::at).reversed());
        return new RiskEngine().find(entries, TODAY).stream()
                .map(r -> r.findings().stream().map(RiskEngine.Finding::code).toList()).toList();
    }

    @Test
    void 평소_소비와_급여_연금은_묻지_않는다() {
        manual(Kind.INCOME, 5, 2_500_000, "급여", "월급");
        manual(Kind.INCOME, 5, 1_500_000, "연금", "연금");
        assertThat(codes()).isEmpty();
    }

    @Test
    void 급여가_전보다_세_배_넘으면_묻는다() {
        manual(Kind.INCOME, 35, 1_000_000, "급여", "월급");
        manual(Kind.INCOME, 5, 3_000_000, "급여", "월급");
        assertThat(codes()).containsExactly(List.of(Code.LARGE_IN));
    }

    @Test
    void 평소보다_큰_지출은_묻고_늘_내던_월세는_묻지_않는다() {
        manual(Kind.EXPENSE, 33, 500_000, "주거/통신", "월세");
        manual(Kind.EXPENSE, 3, 500_000, "주거/통신", "월세");
        manual(Kind.EXPENSE, 2, 900_000, "기타", "이체");
        assertThat(codes()).containsExactly(List.of(Code.LARGE_OUT));
    }

    @Test
    void 처음_보는_큰_수입이_곧바로_나가면_둘_다_묻는다() {
        manual(Kind.INCOME, 2, 1_500_000, "기타", "모르는 사람");
        manual(Kind.EXPENSE, 1, 1_450_000, "기타", "대신 이체");
        assertThat(codes()).containsExactly(List.of(Code.PASS_THROUGH, Code.LARGE_OUT), List.of(Code.LARGE_IN));
    }

    @Test
    void 사기에_쓰이는_말은_금액이_작아도_묻고_상품권은_십만원부터_묻는다() {
        manual(Kind.EXPENSE, 1, 10_000, "기타", "안전계좌 이체");
        manual(Kind.EXPENSE, 2, 200_000, "기타", "문화상품권");
        manual(Kind.EXPENSE, 3, 30_000, "선물/모임", "문화상품권");
        assertThat(codes()).containsExactly(List.of(Code.SCAM_WORD), List.of(Code.GIFT_CARD));
    }

    @Test
    void 한_시간에_몰린_결제는_마지막_것에_한_번만_표시한다() {
        for (int i = 0; i < 4; i++) {
            add(Source.CARD, Kind.EXPENSE, TODAY.minusDays(1).atTime(14, i * 10), 90_000, "온라인쇼핑", "몰");
        }
        assertThat(codes()).containsExactly(List.of(Code.RAPID));
    }

    @Test
    void 오래된_내역은_묻지_않고_이력이_적으면_백만원부터_묻는다() {
        manual(Kind.EXPENSE, RiskEngine.RECENT_DAYS + 1, 5_000_000, "기타", "예전 이체");
        assertThat(codes()).isEmpty();
        entries.clear();
        manual(Kind.EXPENSE, 1, 900_000, "기타", "이체");
        assertThat(codes()).isEmpty();
        manual(Kind.EXPENSE, 1, 1_000_000, "기타", "큰 이체");
        assertThat(codes()).containsExactly(List.of(Code.LARGE_OUT));
    }
}
