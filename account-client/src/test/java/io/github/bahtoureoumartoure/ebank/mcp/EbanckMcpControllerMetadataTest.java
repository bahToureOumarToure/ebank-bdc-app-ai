package io.github.bahtoureoumartoure.ebank.mcp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.ai.mcp.annotation.McpArg;
import org.springframework.ai.mcp.annotation.McpTool;

class EbanckMcpControllerMetadataTest {
  @Test
  void declaresRequiredArgumentsAndReadOnlyHintsForReadTools() {
    Set<String> readOnlyTools =
        Set.of(
            "getAccountById",
            "getAllAccounts",
            "getMyAccounts",
            "getMyAccountById",
            "getMyAccountTransactions");
    Method[] tools =
        Arrays.stream(EBanckMcpController.class.getDeclaredMethods())
            .filter(method -> method.isAnnotationPresent(McpTool.class))
            .toArray(Method[]::new);

    assertEquals(12, tools.length);
    for (Method method : tools) {
      McpTool tool = method.getAnnotation(McpTool.class);
      assertFalse(tool.description().isBlank());
      assertEquals(readOnlyTools.contains(method.getName()), tool.annotations().readOnlyHint());
      for (var parameter : method.getParameters()) {
        McpArg argument = parameter.getAnnotation(McpArg.class);
        assertNotNull(argument);
        assertTrue(argument.required());
        assertFalse(argument.description().isBlank());
      }
    }
  }
}
