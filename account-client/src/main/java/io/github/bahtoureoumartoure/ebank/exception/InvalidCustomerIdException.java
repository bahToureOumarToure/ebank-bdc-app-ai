package io.github.bahtoureoumartoure.ebank.exception;

public class InvalidCustomerIdException extends RuntimeException {
  public InvalidCustomerIdException() {
    super("Customer id must be positive");
  }
}
