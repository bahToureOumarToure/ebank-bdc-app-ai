package io.github.bahtoureoumartoure.ebank.customerservice.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.json.JsonMapper;

// Protège customer-service en OAuth2 Resource Server stateless et restreint les outils d'inspection
// au profil dev.
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class CustomerSecurityConfig {

  @Bean
  SecurityFilterChain customerSecurityFilterChain(
      HttpSecurity http, Environment environment, ObjectProvider<JsonMapper> jsonMapperProvider)
      throws Exception {
    JsonMapper jsonMapper = jsonMapperProvider.getIfAvailable(JsonMapper::new);
    boolean isDevProfile = environment.acceptsProfiles(Profiles.of("dev"));
    KeycloakJwtAuthenticationConverter jwtConverter = new KeycloakJwtAuthenticationConverter();

    // La protection CSRF reste active ; OAuth2ResourceServerConfigurer exempte automatiquement
    // les requêtes porteuses d'un jeton Bearer.
    http.sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(auth -> {
          auth.requestMatchers("/actuator/health", "/actuator/health/**").permitAll();
          if (isDevProfile) {
            // N'expose Swagger, GraphiQL et H2 console sans jeton qu'en développement local.
            auth.requestMatchers(
                    "/swagger-ui/**",
                    "/swagger-ui.html",
                    "/v3/api-docs/**",
                    "/graphiql",
                    "/graphiql/**",
                    "/h2-console/**")
                .permitAll();
          }
          auth.anyRequest().authenticated();
        })
        .oauth2ResourceServer(
            oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtConverter)))
        .exceptionHandling(exceptions ->
            exceptions
                .authenticationEntryPoint((request, response, authException) ->
                    writeProblem(
                        response,
                        request,
                        jsonMapper,
                        HttpStatus.UNAUTHORIZED,
                        "Authentication required",
                        "A valid bearer token is required to access this resource"))
                .accessDeniedHandler((request, response, accessDeniedException) ->
                    writeProblem(
                        response,
                        request,
                        jsonMapper,
                        HttpStatus.FORBIDDEN,
                        "Access denied",
                        "You do not have permission to perform this operation")));

    if (isDevProfile) {
      // Exempte uniquement la console H2 en dev pour ses formulaires HTML et son iframe locale.
      http.csrf(csrf -> csrf.ignoringRequestMatchers("/h2-console/**"))
          .headers(
              headers -> headers.frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin));
    }

    return http.build();
  }

  private static void writeProblem(
      HttpServletResponse response,
      HttpServletRequest request,
      JsonMapper jsonMapper,
      HttpStatus status,
      String title,
      String detail)
      throws IOException {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setTitle(title);
    problem.setInstance(URI.create(request.getRequestURI()));
    response.setStatus(status.value());
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    jsonMapper.writeValue(response.getOutputStream(), problem);
  }
}
