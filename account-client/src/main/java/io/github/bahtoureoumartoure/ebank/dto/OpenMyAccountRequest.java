package io.github.bahtoureoumartoure.ebank.dto;

import io.github.bahtoureoumartoure.ebank.domain.AccountType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// Demande d'ouverture de compte self-service : customerId et solde ne sont jamais fournis ici.
public record OpenMyAccountRequest(
    @NotNull AccountType accountType, @NotBlank @Size(min = 3, max = 3) String currency) {}
