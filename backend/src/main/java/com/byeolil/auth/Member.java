package com.byeolil.auth;

import java.util.List;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

/** 로그인한 사람. 관리자는 고객이 아니므로 customerId가 없다. */
public class Member extends User {

    private final Long customerId;

    public Member(String loginId, String password, Long customerId) {
        super(loginId, password, List.of(new SimpleGrantedAuthority(customerId == null ? "ROLE_ADMIN" : "ROLE_USER")));
        this.customerId = customerId;
    }

    public Long customerId() {
        return customerId;
    }
}
