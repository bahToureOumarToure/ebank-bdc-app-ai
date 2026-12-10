package io.github.bahtoureoumartoure.ebank.apigatewayservice.web;

import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Renvoie un ProblemDetail 503 propre lorsqu'un circuit breaker de la gateway se déclenche.
@RestController
@RequestMapping("/fallback")
public class GatewayFallbackController {
  private static final Set<String> KNOWN_SERVICES =
      Set.of("account-service", "customer-service", "ebank-ai-agent");

  @RequestMapping("/{service}")
  public ResponseEntity<ProblemDetail> fallback(
      @PathVariable String service, ServerHttpRequest request) {
    // Limite le nom affiché à une liste blanche pour ne jamais refléter d'entrée non fiable.
    String safeService = KNOWN_SERVICES.contains(service) ? service : "distant";
    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(
            HttpStatus.SERVICE_UNAVAILABLE,
            "Le service " + safeService + " est temporairement indisponible.");
    problem.setTitle("Service unavailable");
    problem.setInstance(request.getURI());
    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(problem);
  }
}
