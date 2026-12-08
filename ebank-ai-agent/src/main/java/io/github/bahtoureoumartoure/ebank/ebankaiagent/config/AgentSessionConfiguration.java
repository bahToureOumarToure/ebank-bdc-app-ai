package io.github.bahtoureoumartoure.ebank.ebankaiagent.config;

import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AgentSessionConfiguration {

  @Bean
  SessionService sessionService() {
    // Les conversations restent isolées par identifiant, sans dépendre d'une base locale.
    return DefaultSessionService.builder()
        .sessionRepository(InMemorySessionRepository.builder().build())
        .build();
  }
}
