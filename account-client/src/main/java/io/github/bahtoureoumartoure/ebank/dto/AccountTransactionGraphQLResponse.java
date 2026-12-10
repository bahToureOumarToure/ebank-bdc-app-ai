package io.github.bahtoureoumartoure.ebank.dto;

import io.github.bahtoureoumartoure.ebank.domain.TransactionType;

public record AccountTransactionGraphQLResponse(
    Long id,
    String transactionDate,
    String amount,
    TransactionType type,
    String accountId,
    Long customerId) {}
