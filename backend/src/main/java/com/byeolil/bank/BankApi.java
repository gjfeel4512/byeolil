package com.byeolil.bank;

import com.byeolil.money.Account;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** 은행 접속. 지금은 가상 은행뿐이고, 실제 API를 쓰게 되면 이 인터페이스의 구현만 바꾼다. */
public interface BankApi {

    record Bank(String code, String name) {
    }

    /** available이 false면 은행에 있지만 조회가 안 되는 상품이라 금액이 없다. 사용자가 직접 적어야 한다. */
    record Product(String key, Account.Type type, String name, Long balance, BigDecimal rate, LocalDate maturesOn,
                   boolean available) {
    }

    List<Bank> banks();

    List<Product> products(String bankCode, long customerId, LocalDate today);
}
