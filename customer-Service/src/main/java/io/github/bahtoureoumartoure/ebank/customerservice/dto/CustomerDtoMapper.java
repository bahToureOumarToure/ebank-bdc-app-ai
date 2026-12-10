package io.github.bahtoureoumartoure.ebank.customerservice.dto;

import io.github.bahtoureoumartoure.ebank.customerservice.domain.Customer;

public final class CustomerDtoMapper {
  private CustomerDtoMapper() {}

  public static CustomerResponse toResponse(Customer customer) {
    // Le contrat API reste indépendant des annotations et relations de persistance.
    return new CustomerResponse(
        customer.getId(),
        customer.getName(),
        customer.getEmail(),
        customer.getPhone(),
        customer.getUserId());
  }
}
