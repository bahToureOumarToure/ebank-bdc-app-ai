package io.github.bahtoureoumartoure.ebank.ebankaiagent.discord;

import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.requests.GatewayIntent;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// Configure JDA 6 avec les intents messages/MP et active le runner sauf en profil test.
@Configuration
@EnableConfigurationProperties(DiscordProperties.class)
public class DiscordJdaConfiguration {

  @Bean
  @ConditionalOnProperty(name = "discord.enabled", havingValue = "true", matchIfMissing = true)
  DiscordBotRunner discordBotRunner(DiscordProperties properties, DiscordAgentListener listener) {
    // Active uniquement les intents nécessaires à la lecture des messages salon et privés.
    return new DiscordBotRunner(
        properties,
        token ->
            JDABuilder.createDefault(
                    token,
                    GatewayIntent.GUILD_MESSAGES,
                    GatewayIntent.DIRECT_MESSAGES,
                    GatewayIntent.MESSAGE_CONTENT)
                .addEventListeners(listener)
                .build());
  }
}
