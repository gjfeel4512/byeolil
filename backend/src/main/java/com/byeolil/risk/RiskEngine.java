package com.byeolil.risk;

import com.byeolil.money.Entry;
import com.byeolil.service.RuleEngine;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * 보이스피싱 같은 금융사기와 관련 있을 수 있는 수입과 지출을 고른다. 사기라고 단정하지 않고 본인에게 묻기 위한 것이다.
 * 안부를 보는 RuleEngine과 달리 직접 적은 내역도 보며, DB를 모르는 순수 계산이다.
 */
@Component
public class RiskEngine {

    /** 최근 며칠의 내역을 살피는가 */
    public static final int RECENT_DAYS = 30;
    public static final int HISTORY_DAYS = 90;
    static final long LARGE = 300_000;
    static final long LARGE_WITHOUT_HISTORY = 1_000_000;
    static final int MIN_HISTORY = 10;
    static final int RAPID_COUNT = 3;

    private static final Pattern SCAM_WORD = Pattern.compile("안전\\s*계좌|보호\\s*계좌|검찰|금감원|금융감독원|수사\\s*(비|협조)|공탁금|대출\\s*(수수료|보증금)|선입금");
    private static final Pattern GIFT_CARD = Pattern.compile("상품권|기프트\\s*카드");
    private static final long GIFT_CARD_MIN = 100_000;
    private static final Set<String> REGULAR_INCOME = Set.of("급여", "연금", "이자");

    /** 선언 순서가 우선순위다. 한 내역에 여러 규칙이 걸리면 이유는 모두 보여 주고 안내는 앞의 것을 쓴다. */
    public enum Code {
        SCAM_WORD("검찰·경찰·금융감독원은 돈을 보내라거나 안전한 계좌로 옮기라고 하지 않아요."),
        GIFT_CARD("상품권을 사서 번호를 보내 달라는 부탁은 사기일 수 있어요. 가족이 부탁했다면 직접 통화해 확인해 주세요."),
        PASS_THROUGH("받은 돈을 대신 보내거나 찾아 달라는 부탁은 범죄에 이용될 수 있어요."),
        RAPID("카드나 휴대폰을 다른 사람이 쓰고 있지 않은지 확인해 주세요."),
        LARGE_OUT("전화나 문자를 받고 보낸 돈이라면, 상대가 말한 번호가 아니라 원래 알던 번호로 직접 확인해 주세요."),
        LARGE_IN("모르는 돈이라면 쓰거나 직접 돌려보내지 말고 은행에 먼저 알려 주세요.");

        private final String advice;

        Code(String advice) {
            this.advice = advice;
        }

        public String advice() {
            return advice;
        }
    }

    public record Finding(Code code, String reason) {
    }

    /** findings는 우선순위 순서이며 비어 있지 않다. */
    public record Risk(Entry entry, List<Finding> findings) {
    }

    /** entries는 최근 것이 먼저 오는, RECENT_DAYS + HISTORY_DAYS일 동안의 내역. */
    public List<Risk> find(List<Entry> entries, LocalDate today) {
        LocalDateTime from = today.minusDays(RECENT_DAYS).atStartOfDay();
        List<Risk> risks = new ArrayList<>();
        for (Entry e : entries) {
            if (e.at().isBefore(from)) {
                continue;
            }
            List<Finding> found = e.kind() == Entry.Kind.EXPENSE ? expense(e, entries) : income(e, entries);
            if (!found.isEmpty()) {
                risks.add(new Risk(e, found));
            }
        }
        return risks;
    }

    private static List<Finding> expense(Entry e, List<Entry> all) {
        List<Finding> found = new ArrayList<>();
        String text = e.title() + " " + (e.memo() == null ? "" : e.memo());
        Matcher word = SCAM_WORD.matcher(text);
        if (word.find()) {
            found.add(new Finding(Code.SCAM_WORD, "사기에 자주 쓰이는 말이 적혀 있어요: %s".formatted(word.group())));
        }
        if (e.amount() >= GIFT_CARD_MIN && GIFT_CARD.matcher(text).find()) {
            found.add(new Finding(Code.GIFT_CARD, "상품권을 %,d원어치 샀어요.".formatted(e.amount())));
        }
        all.stream().filter(i -> i.kind() == Entry.Kind.INCOME && i.amount() >= LARGE && !REGULAR_INCOME.contains(i.category()))
                .filter(i -> {
                    long days = ChronoUnit.DAYS.between(i.at().toLocalDate(), e.at().toLocalDate());
                    return days >= 0 && days <= 2 && e.amount() >= i.amount() * 0.8 && e.amount() <= i.amount() * 1.1;
                }).findFirst().ifPresent(i -> found.add(new Finding(Code.PASS_THROUGH,
                        "들어온 돈 %,d원이 이틀 안에 거의 그대로 나갔어요.".formatted(i.amount()))));

        List<Entry> past = past(e, all);
        long usual = RuleEngine.p95(past.stream().map(Entry::amount).toList());
        rapid(e, all, past.size(), usual, found);

        // 월세처럼 같은 곳에 비슷하게 내던 돈은 묻지 않는다
        boolean repeated = past.stream().anyMatch(p -> p.title().equals(e.title()) && p.amount() >= e.amount() * 0.8);
        if (!repeated && past.size() < MIN_HISTORY && e.amount() >= LARGE_WITHOUT_HISTORY) {
            found.add(new Finding(Code.LARGE_OUT, "큰돈 %,d원이 나갔어요.".formatted(e.amount())));
        } else if (!repeated && past.size() >= MIN_HISTORY && e.amount() >= LARGE && e.amount() >= 5 * usual) {
            found.add(new Finding(Code.LARGE_OUT, "평소보다 큰돈이 나갔어요. 평소에는 대부분 %,d원 이하예요.".formatted(usual)));
        }
        return found;
    }

    /** 직접 적은 내역은 시각이 없으므로 카드 결제만 본다. 이어진 결제의 마지막 것에 한 번만 표시한다. */
    private static void rapid(Entry e, List<Entry> all, int history, long usual, List<Finding> found) {
        if (e.source() == Entry.Source.MANUAL) {
            return;
        }
        List<Entry> cards = all.stream().filter(x -> x.kind() == Entry.Kind.EXPENSE && x.source() != Entry.Source.MANUAL).toList();
        boolean continues = cards.stream().anyMatch(x -> x.at().isAfter(e.at()) && !x.at().isAfter(e.at().plusHours(1)));
        List<Entry> burst = cards.stream().filter(x -> !x.at().isAfter(e.at()) && x.at().isAfter(e.at().minusHours(1))).toList();
        long sum = burst.stream().mapToLong(Entry::amount).sum();
        if (!continues && burst.size() >= RAPID_COUNT && sum >= LARGE && (history < MIN_HISTORY || sum >= 5 * usual)) {
            found.add(new Finding(Code.RAPID, "한 시간 안에 %d번, 모두 %,d원이 결제됐어요.".formatted(burst.size(), sum)));
        }
    }

    private static List<Finding> income(Entry e, List<Entry> all) {
        if (e.amount() < LARGE) {
            return List.of();
        }
        List<Entry> past = past(e, all);
        if (REGULAR_INCOME.contains(e.category())) {
            // 급여와 연금은 처음 적었다고 묻지 않고, 전보다 세 배 넘게 들어왔을 때만 묻는다
            long max = past.stream().filter(p -> p.category().equals(e.category())).mapToLong(Entry::amount).max().orElse(0);
            return max > 0 && e.amount() >= 3 * max
                    ? List.of(new Finding(Code.LARGE_IN, "평소보다 많이 들어왔어요(%s). 전에는 많아도 %,d원이었어요.".formatted(e.category(), max)))
                    : List.of();
        }
        return past.stream().anyMatch(p -> p.title().equals(e.title()) && p.amount() >= e.amount() * 0.5) ? List.of()
                : List.of(new Finding(Code.LARGE_IN, "처음 보는 곳에서 큰돈 %,d원이 들어왔어요.".formatted(e.amount())));
    }

    /** 이 내역보다 앞선 90일 동안의 같은 종류 내역 */
    private static List<Entry> past(Entry e, List<Entry> all) {
        return all.stream().filter(p -> p.kind() == e.kind() && p.at().isBefore(e.at())
                && !p.at().isBefore(e.at().minusDays(HISTORY_DAYS))).toList();
    }
}
