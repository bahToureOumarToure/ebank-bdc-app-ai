package io.github.bahtoureoumartoure.ebank.configservice;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
// Conserve le profil "native" actif pour lire config-repo/ sans dépôt Git tout en coupant Eureka.
@ActiveProfiles({"native", "test"})
class ConfigServiceApplicationTests {
  @Autowired private MockMvc mockMvc;

  @Test
  void servesAccountServiceAndSharedProperties() throws Exception {
    mockMvc
        .perform(get("/account-service/default"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("account-service"))
        .andExpect(content().string(containsString("\"server.port\":\"8081\"")))
        .andExpect(
            content()
                .string(
                    containsString(
                        "\"ebank.kafka.topics.transactions\":\"${KAFKA_TRANSACTIONS_TOPIC:ebank.transactions}\"")))
        .andExpect(
            content()
                .string(
                    containsString(
                        "\"eureka.client.service-url.defaultZone\":\"${EUREKA_URI:http://localhost:8761/eureka}\"")))
        .andExpect(
            content().string(containsString("\"eureka.instance.prefer-ip-address\":\"true\"")));
  }

  @Test
  void servesCustomerAgentAndGatewayProfiles() throws Exception {
    mockMvc
        .perform(get("/customer-service/default"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("customer-service"))
        .andExpect(content().string(containsString("\"server.port\":\"8082\"")))
        .andExpect(
            content().string(containsString("\"spring.ai.mcp.server.protocol\":\"streamable\"")));

    mockMvc
        .perform(get("/ebank-ai-agent/default"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("ebank-ai-agent"))
        .andExpect(content().string(containsString("\"server.port\":\"8083\"")))
        .andExpect(
            content()
                .string(
                    containsString(
                        "\"spring.ai.mcp.client.initialized\":\"${MCP_CLIENT_INITIALIZED:false}\"")))
        .andExpect(
            content()
                .string(
                    containsString(
                        "\"ebank.kafka.topics.transactions\":\"${KAFKA_TRANSACTIONS_TOPIC:ebank.transactions}\"")));

    mockMvc
        .perform(get("/api-gateway-service/default"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("api-gateway-service"))
        .andExpect(content().string(containsString("\"server.port\":\"8888\"")));
  }

  @Test
  void exposesActuatorHealthEndpoint() throws Exception {
    mockMvc
        .perform(get("/actuator/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"));
  }
}
