package io.github.bahtoureoumartoure.ebank.service;

import io.github.bahtoureoumartoure.ebank.domain.AccountTransaction;

public record TransferResult(
    AccountTransaction debitTransaction, AccountTransaction creditTransaction) {}
