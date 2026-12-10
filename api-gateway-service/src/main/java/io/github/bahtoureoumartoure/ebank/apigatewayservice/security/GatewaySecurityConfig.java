package io.github.bahtoureoumartoure.ebank.apigatewayservice.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

// Protège toutes les routes de la gateway en OAuth2 Resource Server JWT tout en laissant CORS et
// health ouverts.
@Configuration
@EnableWebFluxSecurity
public class GatewaySecurityConfig {

  @Bean
  SecurityWebFilterChain gatewaySecurityWebFilterChain(ServerHttpSecurity http) {
    KeycloakReactiveJwtAuthenticationConverter jwtConverter =
        new KeycloakReactiveJwtAuthenticationConverter();

    return http.csrf(ServerHttpSecurity.CsrfSpec::disable)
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
