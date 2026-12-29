package com.byeolil.bank;

import com.byeolil.money.Account.Type;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Random;
import org.springframework.stereotype.Component;

/** 시연용 가상 은행. 밖으로 접속하지 않는다. 같은 고객과 날짜에는 늘 같은 값을 주고, 날짜가 지나면 잔액이 달라진다. */
@Component
public class VirtualBankApi implements BankApi {

    private static final List<Bank> BANKS = List.of(new Bank("STARLIGHT", "별빛은행"), new Bank("HANGYEOL", "한결은행"),
            new Bank("SAEBOM", "새봄저축은행"), new Bank("NARAE", "나래증권"));
    private static final LocalDate OPENED = LocalDate.of(2026, 3, 1);

    @Override
    public List<Bank> banks() {
        return BANKS;
    }

    @Override
    public List<Product> products(String code, long customerId, LocalDate today) {
        Random r = new Random(customerId * 1_000_003 + code.hashCode());
        long day = Math.floorMod(today.toEpochDay() * 7919 + customerId * 31, 200) * 1_000;
        long months = Math.max(0, ChronoUnit.MONTHS.between(OPENED, today));
        return switch (code) {
            case "STARLIGHT" -> List.of(
                    product(r, Type.CHECKING, "별빛 입출금통장", won(r, 30, 200) + day, "0.10", null),
                    product(r, Type.SAVING, "별빛 정기예금", won(r, 500, 3_000), "3.20", OPENED.plusYears(1)));
            case "HANGYEOL" -> List.of(
                    product(r, Type.CHECKING, "한결 생활통장", won(r, 20, 150) + day, "0.10", null),
                    product(r, Type.LOAN, "한결 전세대출", won(r, 2_000, 6_000) - months * 200_000, "4.10", OPENED.plusYears(2)),
                    new Product(key(r), Type.SAVING, "한결 청약저축", null, null, null, false));
            case "SAEBOM" -> List.of(
                    product(r, Type.SAVING, "새봄 자유적금", (months + 1) * 300_000, "4.00", OPENED.plusYears(1)));
            case "NARAE" -> List.of(
                    product(r, Type.INVEST, "나래 종합계좌", won(r, 100, 1_500) + day * 3, null, null),
                    new Product(key(r), Type.INVEST, "나래 해외채권", null, null, null, false));
            default -> List.of();
        };
    }

    private static Product product(Random r, Type type, String name, long balance, String rate, LocalDate maturesOn) {
        return new Product(key(r), type, name, balance, rate == null ? null : new BigDecimal(rate), maturesOn, true);
    }

    /** 만 원 단위의 금액 */
    private static long won(Random r, int low, int high) {
        return r.nextInt(low, high) * 10_000L;
    }

    private static String key(Random r) {
        return "%03d-***-%04d".formatted(r.nextInt(100, 1_000), r.nextInt(10_000));
    }
}
