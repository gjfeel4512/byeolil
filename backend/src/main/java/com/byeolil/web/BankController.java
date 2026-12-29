package com.byeolil.web;

import com.byeolil.bank.BankService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/customers/{customerId}/banks")
public class BankController {

    public record LinkForm(@NotEmpty(message = "가져올 상품을 골라 주세요.") Set<String> keys) {
    }

    private final BankService banks;

    public BankController(BankService banks) {
        this.banks = banks;
    }

    @GetMapping
    public List<BankService.Status> list(@PathVariable long customerId) {
        return banks.banks(customerId);
    }

    @GetMapping("/{code}/products")
    public List<BankService.Found> find(@PathVariable long customerId, @PathVariable String code) {
        return banks.find(customerId, code);
    }

    @PostMapping("/{code}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void link(@PathVariable long customerId, @PathVariable String code, @Valid @RequestBody LinkForm f) {
        banks.link(customerId, code, f.keys());
    }

    @PostMapping("/{code}/sync")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void sync(@PathVariable long customerId, @PathVariable String code) {
        banks.sync(customerId, code);
    }

    @DeleteMapping("/{code}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlink(@PathVariable long customerId, @PathVariable String code) {
        banks.unlink(customerId, code);
    }
}
