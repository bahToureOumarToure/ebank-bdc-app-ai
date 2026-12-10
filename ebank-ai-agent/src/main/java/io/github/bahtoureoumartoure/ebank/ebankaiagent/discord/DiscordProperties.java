package io.github.bahtoureoumartoure.ebank.ebankaiagent.discord;

import org.springframework.boot.context.properties.ConfigurationProperties;

// Regroupe les propriétés Discord afin d'activer ou couper JDA selon l'environnement.
@ConfigurationProperties(prefix = "discord")
public record DiscordProperties(boolean enabled, String token) {}
