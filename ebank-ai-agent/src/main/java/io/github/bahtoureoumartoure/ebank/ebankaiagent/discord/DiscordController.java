package io.github.bahtoureoumartoure.ebank.ebankaiagent.discord;


import com.zgamelogic.discord.annotations.DiscordMapping;
import io.github.bahtoureoumartoure.ebank.ebankaiagent.agents.EBankAiAgent;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;

import javax.naming.ldap.Control;

@com.zgamelogic.discord.annotations.DiscordController
public class DiscordController {
    private EBankAiAgent eBankAiAgent;

    public  DiscordController(EBankAiAgent eBankAiAgent) {
        this.eBankAiAgent = eBankAiAgent;
    }
    @DiscordMapping
    private void perform(MessageReceivedEvent event) {
        if(event.getAuthor().isBot())
            return;
        String query = event.getMessage().getContentRaw();
        String response = eBankAiAgent.chat(query);
        event.getChannel().sendMessage(response).queue();

    }
}
