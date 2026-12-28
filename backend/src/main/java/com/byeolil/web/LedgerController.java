package com.byeolil.web;

import com.byeolil.money.Entry;
import com.byeolil.money.LedgerService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.YearMonth;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/customers/{customerId}/ledger")
public class LedgerController {

    public record EntryForm(
            @NotNull(message = "지출인지 수입인지 골라 주세요.") Entry.Kind kind,
            @NotNull(message = "날짜를 입력해 주세요.") LocalDate date,
            @NotNull(message = "금액을 입력해 주세요.") @Min(value = 1, message = "금액은 1원 이상이어야 합니다.")
            @Max(value = 100_000_000_000L, message = "금액이 너무 큽니다.") Long amount,
            @NotBlank(message = "분류를 골라 주세요.") @Size(max = 30, message = "분류가 너무 깁니다.") String category,
            @NotBlank(message = "내용을 입력해 주세요.") @Size(max = 60, message = "내용은 60자까지 쓸 수 있습니다.") String title,
            @Size(max = 100, message = "메모는 100자까지 쓸 수 있습니다.") String memo) {

        Entry toEntry(long id) {
            return new Entry(Entry.Source.MANUAL, id, kind, date.atStartOfDay(), amount, category.strip(),
                    title.strip(), blankToNull(memo));
        }
    }

    public record NoteForm(
            @NotBlank(message = "분류를 골라 주세요.") @Size(max = 30, message = "분류가 너무 깁니다.") String category,
            @Size(max = 100, message = "메모는 100자까지 쓸 수 있습니다.") String memo) {
    }

    private final LedgerService ledger;

    public LedgerController(LedgerService ledger) {
        this.ledger = ledger;
    }

    @GetMapping
    public LedgerService.Month month(@PathVariable long customerId,
                                     @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return ledger.month(customerId, month);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public void add(@PathVariable long customerId, @Valid @RequestBody EntryForm f) {
        ledger.add(customerId, f.toEntry(0));
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void edit(@PathVariable long customerId, @PathVariable long id, @Valid @RequestBody EntryForm f) {
        ledger.edit(customerId, f.toEntry(id));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long customerId, @PathVariable long id) {
        ledger.delete(customerId, id);
    }

    /** 카드 결제는 분류와 메모만 바꿀 수 있다. */
    @PutMapping("/card/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void note(@PathVariable long customerId, @PathVariable long id, @Valid @RequestBody NoteForm f) {
        ledger.note(customerId, id, f.category().strip(), blankToNull(f.memo()));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}
