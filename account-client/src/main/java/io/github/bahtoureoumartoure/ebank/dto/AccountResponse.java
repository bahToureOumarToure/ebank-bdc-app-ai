package io.github.bahtoureoumartoure.ebank.dto;

import io.github.bahtoureoumartoure.ebank.domain.AccountStatus;
import io.github.bahtoureoumartoure.ebank.domain.AccountType;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AccountResponse(
    String id,
    LocalDateTime createdAt,
    BigDecimal balance,
    AccountType type,
    AccountStatus status,
    String currency,
    Long customerId,
    AccountCustomerResponse customer) {}
