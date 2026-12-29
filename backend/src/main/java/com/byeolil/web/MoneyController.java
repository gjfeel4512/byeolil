package com.byeolil.web;

import com.byeolil.money.Account;
import com.byeolil.money.MoneyService;
import com.byeolil.money.MoneyService.Money;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/customers/{customerId}")
public class MoneyController {

    private static final long MAX = 100_000_000_000L;

    public record AccountForm(
            @NotNull(message = "종류를 골라 주세요.") Account.Type type,
            @NotBlank(message = "이름을 입력해 주세요.") @Size(max = 30, message = "이름은 30자까지 쓸 수 있습니다.") String name,
            @NotNull(message = "금액을 입력해 주세요.") @Min(value = 0, message = "금액은 0원 이상이어야 합니다.")
            @Max(value = MAX, message = "금액이 너무 큽니다.") Long balance,
            @Size(max = 30, message = "은행·기관은 30자까지 쓸 수 있습니다.") String institution,
            @DecimalMin(value = "0", message = "금리는 0% 이상이어야 합니다.")
            @Digits(integer = 2, fraction = 2, message = "금리는 소수 둘째 자리까지, 100% 미만으로 적어 주세요.") BigDecimal rate,
            LocalDate maturesOn) {

        Account toAccount(long id, long customerId) {
            return Account.manual(id, customerId, type, name.strip(), balance,
                    institution == null || institution.isBlank() ? null : institution.strip(), rate, maturesOn);
        }
    }

    public record BudgetForm(
            @NotNull(message = "예산을 입력해 주세요.") @Min(value = 1, message = "예산은 1원 이상이어야 합니다.")
            @Max(value = MAX, message = "금액이 너무 큽니다.") Long amount) {
    }

    private final MoneyService money;

    public MoneyController(MoneyService money) {
        this.money = money;
    }

    @GetMapping("/money")
    public Money get(@PathVariable long customerId) {
        return money.of(customerId);
    }

    @GetMapping("/accounts/{id}/changes")
    public List<Account.Change> changes(@PathVariable long customerId, @PathVariable long id) {
        return money.changes(customerId, id);
    }

    @PostMapping("/accounts")
    @ResponseStatus(HttpStatus.CREATED)
    public void add(@PathVariable long customerId, @Valid @RequestBody AccountForm f) {
        money.add(f.toAccount(0, customerId));
    }

    @PutMapping("/accounts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void edit(@PathVariable long customerId, @PathVariable long id, @Valid @RequestBody AccountForm f) {
        money.edit(f.toAccount(id, customerId));
    }

    @DeleteMapping("/accounts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long customerId, @PathVariable long id) {
        money.delete(customerId, id);
    }

    @PutMapping("/budget")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void budget(@PathVariable long customerId, @Valid @RequestBody BudgetForm f) {
        money.setBudget(customerId, f.amount());
    }
}
