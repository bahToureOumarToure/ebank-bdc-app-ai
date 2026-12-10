package io.github.bahtoureoumartoure.ebank.exception;

public class CustomerNotFoundException extends RuntimeException {
  public CustomerNotFoundException() {
    super("Customer not found");
  }
}
