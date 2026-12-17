package xyz.power.context;

import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import xyz.power.session.Session;

import java.util.List;

/** 组装系统提示词。 */
public class SystemPromptStage implements AssemblyStage {
    private final String systemPrompt;

    public SystemPromptStage(String systemPrompt) {
        this.systemPrompt = systemPrompt;
    }

    @Override
    public void contribute(List<Message> messages, Session session) {
        messages.add(new SystemMessage(systemPrompt));
    }
}
