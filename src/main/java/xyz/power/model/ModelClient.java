package xyz.power.model;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import xyz.power.config.MccConfig;
import xyz.power.tool.Tool;

import java.util.Collection;
import java.util.List;

/** 调用模型，原样返回 AssistantMessage。 */
public class ModelClient {
    private final ChatModel chatModel;
    private final MccConfig config;
    public ModelClient(MccConfig config) {
        this(config, createChatModel(config));
    }

    private static ChatModel createChatModel(MccConfig config) {
        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .apiKey(config.apiKey())
                .baseUrl(config.baseUrl().strip())
                .build();
        return OpenAiChatModel.builder().options(options).build();
    }
    public ModelClient(MccConfig config,ChatModel chatModel) {
        this.config = config;
        this.chatModel = chatModel;
    }
    public AssistantMessage call(List<Message> messages, Collection<Tool> tools) {
        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(config.model())
                .toolCallbacks(ToolsConverter.toToolCallbacks(tools))
                .build();
        ChatResponse resp = chatModel.call(new Prompt(messages, options));
        return resp.getResult().getOutput();
    }
}
