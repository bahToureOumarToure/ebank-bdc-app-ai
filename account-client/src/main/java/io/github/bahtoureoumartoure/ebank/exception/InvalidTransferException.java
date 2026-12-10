package io.github.bahtoureoumartoure.ebank.exception;

public class InvalidTransferException extends RuntimeException {
  public InvalidTransferException(String message) {
    super(message);
  }
}
