package io.github.bahtoureoumartoure.ebank.ebankaiagent.rest;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

// Traduit les refus d'autorisation @PreAuthorize de l'agent IA en ProblemDetail RFC 9457 (403).
@RestControllerAdvice
public class AgentExceptionHandler {

  @ExceptionHandler(AccessDeniedException.class)
  public ProblemDetail handleAccessDenied(
      AccessDeniedException exception, HttpServletRequest request) {
    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(
            HttpStatus.FORBIDDEN, "You do not have permission to perform this operation");
    problem.setTitle("Access denied");
    problem.setInstance(URI.create(request.getRequestURI()));
    return problem;
  }
}
