package io.github.bahtoureoumartoure.ebank.dto;

import io.github.bahtoureoumartoure.ebank.domain.AccountType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record CreateAccountRequest(
    @NotNull @DecimalMin("0.0") BigDecimal initialBalance,
    @NotNull AccountType accountType,
    @NotBlank String currency,
    @NotNull @Positive Long customerId) {}
