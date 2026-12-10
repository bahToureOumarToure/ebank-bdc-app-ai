package io.github.bahtoureoumartoure.ebank.rest;

import io.github.bahtoureoumartoure.ebank.exception.AccountNotActiveException;
import io.github.bahtoureoumartoure.ebank.exception.AccountNotFoundException;
import io.github.bahtoureoumartoure.ebank.exception.CustomerNotFoundException;
import io.github.bahtoureoumartoure.ebank.exception.CustomerServiceUnavailableException;
import io.github.bahtoureoumartoure.ebank.exception.InsufficientBalanceException;
import io.github.bahtoureoumartoure.ebank.exception.InvalidCustomerIdException;
import io.github.bahtoureoumartoure.ebank.exception.InvalidTransferException;
import io.github.bahtoureoumartoure.ebank.exception.NegativeAmountException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {
  @ExceptionHandler(AccessDeniedException.class)
  public ProblemDetail handleAccessDenied(
      AccessDeniedException exception, HttpServletRequest request) {
    // Convertit les refus @PreAuthorize sur le contrôleur en ProblemDetail 403 cohérent.
    return problem(
        HttpStatus.FORBIDDEN,
        "Access denied",
        "You do not have permission to perform this operation",
        request);
  }

  @ExceptionHandler(AccountNotFoundException.class)
  public ProblemDetail handleAccountNotFound(
      AccountNotFoundException exception, HttpServletRequest request) {
    return problem(HttpStatus.NOT_FOUND, "Account not found", exception.getMessage(), request);
  }

  @ExceptionHandler(CustomerNotFoundException.class)
  public ProblemDetail handleCustomerNotFound(
      CustomerNotFoundException exception, HttpServletRequest request) {
    return problem(HttpStatus.NOT_FOUND, "Customer not found", exception.getMessage(), request);
  }

  @ExceptionHandler(InvalidCustomerIdException.class)
  public ProblemDetail handleInvalidCustomerId(
      InvalidCustomerIdException exception, HttpServletRequest request) {
    return problem(HttpStatus.BAD_REQUEST, "Invalid customer id", exception.getMessage(), request);
  }

  @ExceptionHandler(InvalidTransferException.class)
  public ProblemDetail handleInvalidTransfer(
      InvalidTransferException exception, HttpServletRequest request) {
    return problem(HttpStatus.BAD_REQUEST, "Invalid transfer", exception.getMessage(), request);
  }

  @ExceptionHandler(CustomerServiceUnavailableException.class)
  public ProblemDetail handleCustomerServiceUnavailable(
      CustomerServiceUnavailableException exception, HttpServletRequest request) {
    return problem(
        HttpStatus.SERVICE_UNAVAILABLE,
        "Customer service unavailable",
        exception.getMessage(),
        request);
  }

  @ExceptionHandler(AccountNotActiveException.class)
  public ProblemDetail handleAccountNotActive(
      AccountNotActiveException exception, HttpServletRequest request) {
    return problem(
        HttpStatus.UNPROCESSABLE_ENTITY, "Account not active", exception.getMessage(), request);
  }

  @ExceptionHandler(InsufficientBalanceException.class)
  public ProblemDetail handleInsufficientBalance(
      InsufficientBalanceException exception, HttpServletRequest request) {
    return problem(
        HttpStatus.UNPROCESSABLE_ENTITY, "Insufficient balance", exception.getMessage(), request);
  }

  @ExceptionHandler(NegativeAmountException.class)
  public ProblemDetail handleInvalidAmount(
      NegativeAmountException exception, HttpServletRequest request) {
    return problem(HttpStatus.BAD_REQUEST, "Invalid amount", exception.getMessage(), request);
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ProblemDetail handleValidation(
      MethodArgumentNotValidException exception, HttpServletRequest request) {
    ProblemDetail problem =
        problem(
            HttpStatus.BAD_REQUEST,
            "Request validation failed",
            "One or more request fields are invalid",
            request);
    Map<String, String> errors = new LinkedHashMap<>();
    exception
        .getBindingResult()
        .getFieldErrors()
        .forEach(error -> errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
    problem.setProperty("errors", errors);
    return problem;
  }

  private ProblemDetail problem(
      HttpStatus status, String title, String detail, HttpServletRequest request) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setTitle(title);
    problem.setInstance(URI.create(request.getRequestURI()));
    return problem;
  }
}
