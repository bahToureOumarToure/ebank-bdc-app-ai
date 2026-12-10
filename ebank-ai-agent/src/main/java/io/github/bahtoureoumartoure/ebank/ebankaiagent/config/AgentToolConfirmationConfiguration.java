package io.github.bahtoureoumartoure.ebank.ebankaiagent.config;

import java.util.Set;
import org.springframework.ai.model.tool.ToolCallConfirmationPolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AgentToolConfirmationConfiguration {
  private static final Set<String> READ_ONLY_TOOLS =
      Set.of(
          "getAccountById",
          "getAllAccounts",
          "getAllCustomers",
          "getCustomerById",
          "getMyAccounts",
          "getMyAccountById",
          "getMyAccountTransactions",
          "getMyProfile");

  @Bean
  ToolCallConfirmationPolicy bankingToolConfirmationPolicy() {
    // Les outils d'écriture, y compris les futurs outils inconnus, restent bloqués par défaut.
    return (toolCall, toolMetadata) ->
        READ_ONLY_TOOLS.stream()
            .noneMatch(readOnlyName ->
                toolCall.name().equals(readOnlyName)
                    || toolCall.name().endsWith("_" + readOnlyName));
  }
}
