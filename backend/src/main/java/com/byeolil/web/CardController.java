package com.byeolil.web;

import com.byeolil.card.CardService;
import com.byeolil.card.SharedCard;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/customers/{customerId}/cards")
public class CardController {

    private static final long MAX = 100_000_000L;

    public record InviteForm(
            @NotNull(message = "카드 종류를 골라 주세요.") SharedCard.Kind kind,
            @NotBlank(message = "아이디를 입력해 주세요.") @Size(max = 30, message = "아이디가 너무 깁니다.") String loginId) {
    }

    public record ControlForm(
            @NotNull(message = "사용 여부가 필요합니다.") Boolean suspended,
            @Min(value = 1, message = "한도는 1원 이상이어야 합니다.")
            @Max(value = MAX, message = "금액이 너무 큽니다.") Long monthlyLimit) {
    }

    public record PayForm(
            @NotNull(message = "금액을 입력해 주세요.") @Min(value = 1, message = "금액은 1원 이상이어야 합니다.")
            @Max(value = MAX, message = "금액이 너무 큽니다.") Long amount,
            @NotBlank(message = "가게 이름을 입력해 주세요.") @Size(max = 60, message = "가게 이름이 너무 깁니다.") String merchant,
            @NotBlank(message = "분류를 골라 주세요.") @Size(max = 30, message = "분류가 너무 깁니다.") String category) {
    }

    public record SettleForm(@NotNull(message = "금액이 필요합니다.") Long amount) {
    }

    /** declined가 null이면 승인이다. */
    public record PayResult(String declined) {
    }

    private final CardService cards;

    public CardController(CardService cards) {
        this.cards = cards;
    }

    @GetMapping
    public CardService.Overview list(@PathVariable long customerId) {
        return cards.of(customerId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public void invite(@PathVariable long customerId, @Valid @RequestBody InviteForm f) {
        cards.invite(customerId, f.kind(), f.loginId().strip());
    }

    @PostMapping("/{id}/accept")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void accept(@PathVariable long customerId, @PathVariable long id) {
        cards.accept(customerId, id);
    }

    @PostMapping("/{id}/end")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void end(@PathVariable long customerId, @PathVariable long id) {
        cards.end(customerId, id);
    }

    @PutMapping("/{id}/control")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void control(@PathVariable long customerId, @PathVariable long id, @Valid @RequestBody ControlForm f) {
        cards.control(customerId, id, f.suspended(), f.monthlyLimit());
    }

    @PostMapping("/{id}/payments")
    public PayResult pay(@PathVariable long customerId, @PathVariable long id, @Valid @RequestBody PayForm f) {
        return new PayResult(cards.pay(customerId, id, f.amount(), f.merchant().strip(), f.category().strip()));
    }

    @PostMapping("/{id}/settle")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void settle(@PathVariable long customerId, @PathVariable long id, @Valid @RequestBody SettleForm f) {
        cards.settle(customerId, id, f.amount());
    }
}
