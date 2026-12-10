package io.github.bahtoureoumartoure.ebank.dto;

public record TransferResponse(
    AccountTransactionResponse debitTransaction, AccountTransactionResponse creditTransaction) {}
