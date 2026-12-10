package io.github.bahtoureoumartoure.ebank.customerservice.service;

import io.github.bahtoureoumartoure.ebank.customerservice.domain.Customer;

// Distingue une première création (201) d'une réexécution idempotente (200) lors de l'onboarding.
public record OnboardingResult(Customer customer, boolean created) {}
