package com.bank.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class BankingController {
    public record OpenAccount(
            @NotBlank @Size(max = 100) String owner,
            @NotNull @PositiveOrZero @Digits(integer = 12, fraction = 2) BigDecimal initialBalance) {}

    public record NewTransfer(
            @NotNull UUID sourceId,
            @NotNull UUID targetId,
            @NotNull @Positive @Digits(integer = 12, fraction = 2) BigDecimal amount) {}

    private final BankingService service;

    public BankingController(BankingService service) {
        this.service = service;
    }

    @PostMapping("/accounts")
    @ResponseStatus(HttpStatus.CREATED)
    Account open(@Valid @RequestBody OpenAccount body) {
        return service.open(body.owner(), body.initialBalance());
    }

    @GetMapping("/accounts/{id}")
    Account get(@PathVariable UUID id) {
        return service.get(id);
    }

    @GetMapping("/accounts/{id}/transfers")
    List<Transfer> history(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.history(id, PageRequest.of(page, size)).getContent();
    }

    @PostMapping("/transfers")
    @ResponseStatus(HttpStatus.CREATED)
    Transfer transfer(
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 64) String key,
            @Valid @RequestBody NewTransfer body) {
        return service.transfer(key, body.sourceId(), body.targetId(), body.amount());
    }

    /** Même clé envoyée au même instant pour d'autres comptes : la contrainte UNIQUE tranche. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail conflict() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Requête en conflit avec une autre");
    }
}
