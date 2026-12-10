package io.github.bahtoureoumartoure.ebank.customerservice.exception;

public class CustomerNotFoundException extends RuntimeException {
  public CustomerNotFoundException() {
    super("Customer not found");
  }
}
