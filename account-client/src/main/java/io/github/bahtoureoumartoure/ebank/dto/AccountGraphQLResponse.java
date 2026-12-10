package io.github.bahtoureoumartoure.ebank.dto;

import io.github.bahtoureoumartoure.ebank.domain.AccountStatus;
import io.github.bahtoureoumartoure.ebank.domain.AccountType;

public record AccountGraphQLResponse(
    String id,
    String createdAt,
    String balance,
    AccountType type,
    AccountStatus status,
    String currency,
    Long customerId,
    AccountCustomerResponse customer) {}
