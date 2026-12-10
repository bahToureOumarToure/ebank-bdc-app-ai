package io.github.bahtoureoumartoure.ebank.apigatewayservice.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.server.resource.web.server.authentication.ServerBearerTokenAuthenticationConverter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authentication.AuthenticationConverterServerWebExchangeMatcher;
import org.springframework.security.web.server.csrf.CsrfWebFilter;
import org.springframework.security.web.server.util.matcher.AndServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.NegatedServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatchers;

// Protège toutes les routes de la gateway en OAuth2 Resource Server JWT tout en laissant CORS et
// health ouverts.
@Configuration
@EnableWebFluxSecurity
public class GatewaySecurityConfig {

  @Bean
  SecurityWebFilterChain gatewaySecurityWebFilterChain(ServerHttpSecurity http) {
    KeycloakReactiveJwtAuthenticationConverter jwtConverter =
        new KeycloakReactiveJwtAuthenticationConverter();
    // Personnaliser requireCsrfProtectionMatcher désactive la dérogation Bearer par défaut en
    // WebFlux : on réunit explicitement la négation Bearer et /fallback/** avec le matcher CSRF.
    ServerWebExchangeMatcher bearerTokenMatcher =
        new AuthenticationConverterServerWebExchangeMatcher(
            new ServerBearerTokenAuthenticationConverter());
    ServerWebExchangeMatcher fallbackMatcher =
        ServerWebExchangeMatchers.pathMatchers("/fallback/**");
    ServerWebExchangeMatcher csrfMatcher =
        new AndServerWebExchangeMatcher(
            CsrfWebFilter.DEFAULT_CSRF_MATCHER,
            new NegatedServerWebExchangeMatcher(bearerTokenMatcher),
            new NegatedServerWebExchangeMatcher(fallbackMatcher));

    return http.csrf(csrf -> csrf.requireCsrfProtectionMatcher(csrfMatcher))
        // Laisse passer le traitement CORS global sur les routes Gateway.
        .cors(Customizer.withDefaults())
        .authorizeExchange(exchanges ->
            exchanges
                // Autorise les preflight CORS du navigateur avant l'envoi du jeton Bearer.
                .pathMatchers(HttpMethod.OPTIONS, "/**")
                .permitAll()
                .pathMatchers("/actuator/health", "/actuator/health/**", "/fallback/**")
                .permitAll()
                .anyExchange()
                .authenticated())
        .oauth2ResourceServer(
            oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtConverter)))
        .build();
  }
}
