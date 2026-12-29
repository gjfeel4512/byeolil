package com.byeolil.agent;

import com.byeolil.domain.SafetyCase;
import com.byeolil.mapper.CustomerMapper;
import com.byeolil.money.Account;
import com.byeolil.money.Entry;
import com.byeolil.money.LedgerService;
import com.byeolil.money.MoneyService;
import com.byeolil.web.CustomerController;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

/**
 * 별이가 쓸 수 있는 도구. 고객 번호는 모델이 고르지 못하고 서버가 정하므로 다른 사람의 정보는 볼 수 없다.
 * 상태를 바꾸는 도구는 없다. propose_*는 화면에 버튼을 띄울 뿐이고 실행은 사용자가 한다.
 */
@Component
public class AgentTools {

    static final String PROPOSE_SAFE = "propose_safe";
    static final String PROPOSE_HELP = "propose_help";

    private static final List<Map<String, Object>> SPECS = List.of(
            spec("get_status", "지금 안부 상태를 본다: 결제가 없던 일수, 진행 중인 안부 확인, 최근 결제", Map.of()),
            spec("get_spending", "최근 N일의 소비 합계, 건수, 분류별 금액, 그 직전 같은 기간의 합계를 본다",
                    Map.of("days", Map.of("type", "integer", "description", "1~90. 일주일은 7, 한 달은 30"))),
            spec("get_money", "자산, 빚, 순자산, 계좌별 잔액, 이번 달 소비와 분류별 금액(병원비, 식비 등), 예산, 지난달과의 비교를 본다", Map.of()),
            spec("get_guardians", "등록된 보호자의 이름과 관계를 본다", Map.of()),
            spec(PROPOSE_SAFE, "사용자가 무사하다고 말했을 때 '별일 없어요' 버튼을 화면에 띄운다", Map.of()),
            spec(PROPOSE_HELP, "사용자가 도움이 필요하다고 말했을 때 보호자 알림 버튼을 화면에 띄운다", Map.of()));

    /** 진행 중인 확인이 없으면 propose_safe를 아예 보여주지 않는다. */
    static List<Map<String, Object>> specs(boolean hasCase) {
        return hasCase ? SPECS : SPECS.stream()
                .filter(s -> !PROPOSE_SAFE.equals(((Map<?, ?>) s.get("function")).get("name"))).toList();
    }

    private final CustomerController api;
    private final CustomerMapper customers;
    private final LedgerService ledger;
    private final MoneyService moneyService;

    public AgentTools(CustomerController api, CustomerMapper customers, LedgerService ledger,
                      MoneyService moneyService) {
        this.api = api;
        this.customers = customers;
        this.ledger = ledger;
        this.moneyService = moneyService;
    }

    private static Map<String, Object> spec(String name, String description, Map<String, Object> properties) {
        return Map.of("type", "function", "function", Map.of("name", name, "description", description,
                "parameters", Map.of("type", "object", "properties", properties,
                        "required", List.copyOf(properties.keySet()))));
    }

    /** 모델이 도구를 부르지 않고 짐작으로 답하는 일이 있어, 자주 묻는 사실은 매번 함께 넘긴다. */
    String facts(long customerId, LocalDateTime now) {
        return String.join("\n", money(customerId), run("get_guardians", Map.of(), customerId, now), status(customerId));
    }

    String run(String name, Map<?, ?> args, long customerId, LocalDateTime now) {
        return switch (name) {
            case "get_status" -> status(customerId);
            case "get_spending" -> spending(customerId, args.get("days"), now);
            case "get_money" -> money(customerId);
            case "get_guardians" -> customers.guardians(customerId).stream()
                    .map(g -> g.name() + "(" + g.relation() + ")").collect(Collectors.collectingAndThen(Collectors.joining(", "),
                            x -> "보호자: " + (x.isEmpty() ? "등록된 사람 없음" : x)));
            case PROPOSE_SAFE, PROPOSE_HELP -> "버튼을 띄웠다. 아직 처리된 것은 없다. 버튼을 눌러 달라고 짧게 안내할 것.";
            default -> "없는 도구입니다.";
        };
    }

    private String status(long customerId) {
        var s = api.summary(customerId);
        SafetyCase c = s.activeCase();
        String check = c == null ? "진행 중인 안부 확인 없음"
                : switch (c.status()) {
                    case SELF_CHECK -> "안부 확인 중(본인 응답 대기). 이유: " + c.reason();
                    case GUARDIAN_NOTIFIED -> "보호자에게 이미 알림. 이유: " + c.reason();
                    default -> "종료됨";
                };
        String gap = s.gap() == null ? "평소 패턴을 배우는 중"
                : "결제 없이 지난 날 %d일, 안부를 묻는 기준 %d일".formatted(s.gap().days(), s.gap().threshold());
        String recent = s.recent().stream().limit(3)
                .map(t -> "%s %s %,d원".formatted(t.occurredAt().toLocalDate(), t.merchant(), t.amount()))
                .collect(Collectors.joining(", "));
        return "%s\n%s\n최근 결제: %s".formatted(check, gap, recent.isEmpty() ? "없음" : recent);
    }

    String money(long customerId) {
        var m = moneyService.of(customerId);
        String accounts = m.accounts().stream().map(a -> "%s %,d원%s".formatted(a.name(), a.balance(),
                a.type() == Account.Type.LOAN ? "(빚)" : "")).collect(Collectors.joining(", "));
        String budget = m.budget() == null ? "예산을 정하지 않음"
                : m.spent() > m.budget() ? "예산 %,d원을 %,d원 넘음".formatted(m.budget(), m.spent() - m.budget())
                : "예산 %,d원 중 %,d원 남음".formatted(m.budget(), m.budget() - m.spent());
        LocalDate month = m.now().toLocalDate().withDayOfMonth(1);
        List<Entry> lastMonth = expenses(customerId, month.minusMonths(1), month);
        Map<String, Long> whole = byCategory(lastMonth);
        Map<String, Long> sameDay = byCategory(lastMonth.stream()
                .filter(e -> !e.at().isAfter(m.now().minusMonths(1))).toList());
        Map<String, Long> current = m.categories().stream()
                .collect(Collectors.toMap(MoneyService.Category::name, MoneyService.Category::amount));
        String categories = Stream.concat(m.categories().stream().map(MoneyService.Category::name),
                        whole.keySet().stream().filter(k -> !current.containsKey(k)).sorted())
                .map(k -> {
                    long a = current.getOrDefault(k, 0L);
                    long b = sameDay.getOrDefault(k, 0L);
                    return "- %s: 이번 달 %,d원, 지난달 같은 날까지 %,d원(이번 달이 %s), 지난달 전체 %,d원".formatted(k, a, b,
                            a == b ? "같음" : "%,d원 %s".formatted(Math.abs(a - b), a > b ? "많음" : "적음"),
                            whole.getOrDefault(k, 0L));
                }).collect(Collectors.joining("\n"));
        long diff = m.spent() - m.previousSpent();
        return ("순자산 %,d원 (자산 %,d원, 빚 %,d원)\n계좌: %s\n이번 달 소비 %,d원, %s\n분류별 소비:\n%s\n"
                + "지난달 같은 날까지 소비 %,d원. 이번 달이 그때보다 %,d원 %s\n지난달 한 달 전체 소비 %,d원")
                .formatted(m.net(), m.assets(), m.debts(), accounts.isEmpty() ? "없음" : accounts, m.spent(), budget,
                        categories.isEmpty() ? "없음" : categories, m.previousSpent(), Math.abs(diff),
                        diff > 0 ? "많음" : diff < 0 ? "적음" : "차이 없음", m.months().get(m.months().size() - 2).amount());
    }

    private String spending(long customerId, Object rawDays, LocalDateTime now) {
        int days = rawDays instanceof Number n ? (int) Math.min(90, Math.max(1, n.longValue())) : 30;
        LocalDate from = now.toLocalDate().minusDays(days - 1L);
        List<Entry> current = expenses(customerId, from, now.toLocalDate().plusDays(1));
        List<Entry> before = expenses(customerId, from.minusDays(days), from);
        // 계산은 모두 여기서 끝낸다. 언어 모델에 덧셈을 시키면 틀릴 수 있다.
        Map<String, Long> byCategory = current.stream().collect(Collectors.groupingBy(Entry::category,
                LinkedHashMap::new, Collectors.summingLong(Entry::amount)));
        String categories = byCategory.entrySet().stream()
                .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder())).limit(5)
                .map(e -> "%s %,d원".formatted(e.getKey(), e.getValue())).collect(Collectors.joining(", "));
        long sum = sum(current);
        long diff = sum - sum(before);
        return "%s ~ %s (%d일): 합계 %,d원, %d건\n많이 쓴 분류: %s\n직전 %d일 합계 %,d원, 그때보다 %,d원 %s".formatted(
                from, now.toLocalDate(), days, sum, current.size(), categories.isEmpty() ? "없음" : categories,
                days, sum(before), Math.abs(diff), diff > 0 ? "늘었음" : diff < 0 ? "줄었음" : "차이 없음");
    }

    private static Map<String, Long> byCategory(List<Entry> list) {
        return list.stream().collect(Collectors.groupingBy(Entry::category, Collectors.summingLong(Entry::amount)));
    }

    private List<Entry> expenses(long customerId, LocalDate from, LocalDate toExclusive) {
        return ledger.between(customerId, from.atStartOfDay(), toExclusive.atStartOfDay()).stream()
                .filter(e -> e.kind() == Entry.Kind.EXPENSE).toList();
    }

    private static long sum(List<Entry> list) {
        return list.stream().mapToLong(Entry::amount).sum();
    }
}
