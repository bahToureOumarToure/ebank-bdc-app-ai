package io.github.bahtoureoumartoure.ebank.ebankaiagent.rest;

import com.openai.errors.OpenAIException;
import com.openai.errors.PermissionDeniedException;
import com.openai.errors.RateLimitException;
import com.openai.errors.UnauthorizedException;
import io.modelcontextprotocol.client.transport.McpHttpClientTransportAuthorizationException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

// Traduit les erreurs d'autorisation, LLM et MCP de l'agent IA en ProblemDetail RFC 9457 sans
// jamais exposer de secret ni de trace interne.
@RestControllerAdvice
public class AgentExceptionHandler {
  private static final Logger LOGGER = LoggerFactory.getLogger(AgentExceptionHandler.class);

  @ExceptionHandler(AccessDeniedException.class)
  public ProblemDetail handleAccessDenied(
      AccessDeniedException exception, HttpServletRequest request) {
    return problem(
        HttpStatus.FORBIDDEN,
        "Access denied",
        "You do not have permission to perform this operation",
        request);
  }

  @ExceptionHandler(ResponseStatusException.class)
  public ProblemDetail handleResponseStatus(
      ResponseStatusException exception, HttpServletRequest request) {
    String detail =
        exception.getReason() != null && !exception.getReason().isBlank()
            ? exception.getReason()
            : "Invalid agent request.";
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(exception.getStatusCode(), detail);
    problem.setTitle("Agent request error");
    problem.setInstance(URI.create(request.getRequestURI()));
    return problem;
  }

  @ExceptionHandler(RuntimeException.class)
  public ProblemDetail handleUpstreamRuntime(
      RuntimeException exception, HttpServletRequest request) {
    Throwable cursor = exception;
    while (cursor != null) {
      if (cursor instanceof McpHttpClientTransportAuthorizationException) {
        LOGGER.warn(
            "MCP tool server authorization failure ({})", cursor.getClass().getSimpleName());
        return problem(
            HttpStatus.BAD_GATEWAY,
            "MCP authorization error",
            "Le serveur d'outils bancaires MCP a refusé l'autorisation pour cette session.",
            request);
      }
      if (cursor instanceof UnauthorizedException || cursor instanceof PermissionDeniedException) {
        LOGGER.warn("LLM provider authentication failed ({})", cursor.getClass().getSimpleName());
        return problem(
            HttpStatus.SERVICE_UNAVAILABLE,
            "LLM provider unavailable",
            "Le fournisseur LLM (Groq) a refusé l'authentification. Vérifiez GROQ_API_KEY.",
            request);
      }
      if (cursor instanceof RateLimitException) {
        LOGGER.warn("LLM provider rate limit reached ({})", cursor.getClass().getSimpleName());
        return problem(
            HttpStatus.SERVICE_UNAVAILABLE,
            "LLM provider unavailable",
            "Le fournisseur LLM (Groq) limite temporairement les requêtes. Réessayez dans quelques instants.",
            request);
      }
      if (cursor instanceof OpenAIException) {
        LOGGER.warn("LLM provider error ({})", cursor.getClass().getSimpleName());
        return problem(
            HttpStatus.SERVICE_UNAVAILABLE,
            "LLM provider unavailable",
            "Le fournisseur d'intelligence artificielle est momentanément indisponible. Réessayez dans quelques instants.",
            request);
      }
      if (cursor instanceof RestClientResponseException responseException) {
        int statusCode = responseException.getStatusCode().value();
        LOGGER.warn("Upstream LLM HTTP error (status={})", statusCode);
        String detail =
            (statusCode == 401 || statusCode == 403)
                ? "Le fournisseur LLM (Groq) a refusé l'authentification. Vérifiez GROQ_API_KEY."
                : "Le fournisseur d'intelligence artificielle a renvoyé une erreur. Réessayez plus tard.";
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "LLM provider unavailable", detail, request);
      }
      String simpleName = cursor.getClass().getSimpleName();
      if ("NonTransientAiException".equals(simpleName)) {
        LOGGER.warn("LLM provider rejected chat request ({})", simpleName);
        String raw = cursor.getMessage() == null ? "" : cursor.getMessage();
        boolean authFailure =
            raw.contains("401")
                || raw.contains("403")
                || raw.contains("invalid_api_key")
                || raw.contains("Invalid API Key");
        String detail =
            authFailure
                ? "Le fournisseur LLM (Groq) a refusé l'authentification. Vérifiez GROQ_API_KEY."
                : "Le fournisseur d'intelligence artificielle a renvoyé une erreur. Réessayez plus tard.";
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "LLM provider unavailable", detail, request);
      }
      if ("TransientAiException".equals(simpleName)
          || "RetryException".equals(simpleName)
          || cursor instanceof RestClientException) {
        LOGGER.warn("Transient LLM provider failure ({})", simpleName);
        return problem(
            HttpStatus.SERVICE_UNAVAILABLE,
            "LLM provider unavailable",
            "Le fournisseur d'intelligence artificielle est momentanément indisponible. Réessayez dans quelques instants.",
            request);
      }
      cursor = cursor.getCause();
    }
    throw exception;
  }

  private static ProblemDetail problem(
      HttpStatus status, String title, String detail, HttpServletRequest request) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setTitle(title);
    problem.setInstance(URI.create(request.getRequestURI()));
    return problem;
  }
}
