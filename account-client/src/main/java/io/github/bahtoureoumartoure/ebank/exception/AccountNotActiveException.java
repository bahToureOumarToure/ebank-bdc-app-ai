package io.github.bahtoureoumartoure.ebank.exception;

public class AccountNotActiveException extends RuntimeException {
  public AccountNotActiveException(String message) {
    super(message);
  }
}
