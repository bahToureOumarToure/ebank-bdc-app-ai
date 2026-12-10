package io.github.bahtoureoumartoure.ebank.ebankaiagent.agents;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ToolConfirmationRequest(
    @NotBlank @Size(max = 128) @Pattern(regexp = "[A-Za-z0-9._:-]+") String conversationId,
    @NotBlank @Pattern(regexp = "[0-9a-fA-F-]{36}") String confirmationId,
    @NotNull Boolean approved) {}
