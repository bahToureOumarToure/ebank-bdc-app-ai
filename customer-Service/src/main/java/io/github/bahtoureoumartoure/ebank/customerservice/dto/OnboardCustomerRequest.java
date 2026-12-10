package io.github.bahtoureoumartoure.ebank.customerservice.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Requête d'onboarding self-service : l'identité Keycloak (sub) provient uniquement du JWT.
public record OnboardCustomerRequest(
    @NotBlank @Size(max = 100) String name,
    @NotBlank @Email @Size(max = 254) String email,
    @Size(max = 32) String phone) {}
