package io.github.bahtoureoumartoure.ebank.dto;

import io.github.bahtoureoumartoure.ebank.domain.TransactionType;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AccountTransactionResponse(
    Long id,
    LocalDateTime transactionDate,
    BigDecimal amount,
    TransactionType type,
    String accountId,
    Long customerId) {}
