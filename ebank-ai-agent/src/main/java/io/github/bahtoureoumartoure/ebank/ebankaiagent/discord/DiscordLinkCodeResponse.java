package io.github.bahtoureoumartoure.ebank.ebankaiagent.discord;

import java.time.Instant;

public record DiscordLinkCodeResponse(String code, Instant expiresAt) {}
