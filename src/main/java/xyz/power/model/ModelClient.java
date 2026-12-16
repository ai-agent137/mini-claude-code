package xyz.power.model;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import xyz.power.tool.Tool;

import java.util.Collection;
import java.util.List;

/** 调用模型，原样返回 AssistantMessage。 */
public class ModelClient {
    public AssistantMessage call(List<Message> messages, Collection<Tool> tools) {
        return new AssistantMessage("test");
    }
}
