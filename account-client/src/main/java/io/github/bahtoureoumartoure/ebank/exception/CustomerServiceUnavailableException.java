package io.github.bahtoureoumartoure.ebank.exception;

public class CustomerServiceUnavailableException extends RuntimeException {
  public CustomerServiceUnavailableException(Throwable cause) {
    super("Customer service is unavailable", cause);
  }
}
