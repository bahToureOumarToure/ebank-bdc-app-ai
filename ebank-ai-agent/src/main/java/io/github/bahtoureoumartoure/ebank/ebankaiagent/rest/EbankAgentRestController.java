package io.github.bahtoureoumartoure.ebank.ebankaiagent.rest;

import io.github.bahtoureoumartoure.ebank.ebankaiagent.agents.EBankAiAgent;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class EbankAgentRestController {
    private final EBankAiAgent eBankAiAgent;

    public EbankAgentRestController(EBankAiAgent eBankAiAgent) {
        this.eBankAiAgent = eBankAiAgent;
    }
@GetMapping(value = "/chat", produces = MediaType.TEXT_PLAIN_VALUE)
    public String chat(String query) {
        return eBankAiAgent.chat(query);
    }


}
