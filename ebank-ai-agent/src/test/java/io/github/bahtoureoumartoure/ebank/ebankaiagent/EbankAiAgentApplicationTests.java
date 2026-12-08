package io.github.bahtoureoumartoure.ebank.ebankaiagent;

import com.zgamelogic.discord.components.DiscordBot;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
@ActiveProfiles("test")
@Import(EbankAiAgentApplicationTests.TestToolConfiguration.class)
class EbankAiAgentApplicationTests {

    // Ces substituts évitent tout appel à des services externes pendant les tests.
    @MockitoBean
    private ChatModel chatModel;

    @MockitoBean
    private DiscordBot discordBot;

    @TestConfiguration
    static class TestToolConfiguration {
        @Bean
        ToolCallbackProvider toolCallbackProvider() {
            return () -> new ToolCallback[0];
        }
    }

    @Test
    void contextLoads() {
    }

}
