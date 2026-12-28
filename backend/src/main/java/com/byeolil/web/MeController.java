package com.byeolil.web;

import com.byeolil.auth.Member;
import com.byeolil.domain.Customer;
import com.byeolil.mapper.CustomerMapper;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MeController {

    /** customer가 null이면 관리자다. */
    public record Me(String loginId, Customer customer) {
    }

    private final CustomerMapper customers;

    public MeController(CustomerMapper customers) {
        this.customers = customers;
    }

    @GetMapping("/api/me")
    public Me me(@AuthenticationPrincipal Member m) {
        return new Me(m.getUsername(), m.customerId() == null ? null : customers.find(m.customerId()));
    }
}
