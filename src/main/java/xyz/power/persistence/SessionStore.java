package xyz.power.persistence;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.deser.std.StdDeserializer;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;
import org.springframework.ai.chat.messages.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static java.nio.file.StandardOpenOption.APPEND;
import static java.nio.file.StandardOpenOption.CREATE;

public class SessionStore {
    /**
     * 思考模式思维链在助手消息 metadata 里的键。与 Spring AI 2.0 回传 {@code reasoning_content} 时读取的键一致。
     */
    public static final String REASONING_CONTENT = "reasoningContent";
    private static final TypeReference<List<AssistantMessage.ToolCall>> TOOL_CALLS = new TypeReference<>() {};
    private static final TypeReference<List<ToolResponseMessage.ToolResponse>> TOOL_RESPONSES = new TypeReference<>() {};

    private final Path logFile;
    private final ObjectMapper json;
    public SessionStore(Path logFile) {
        this.logFile = logFile;
        this.json = new ObjectMapper();
        SimpleModule module = new SimpleModule();
        JsonSerializer serializer = new JsonSerializer();
        module.addSerializer(UserMessage.class, serializer);
        module.addSerializer(AssistantMessage.class, serializer);
        module.addSerializer(ToolResponseMessage.class, serializer);
        module.addDeserializer(Message.class, new JsonDeserializer());
        json.registerModule(module);
    }
    public static SessionStore disabled() {
        return new SessionStore(null);
    }
    public synchronized void append(Message message) {
        if (logFile == null) {
            return;
        }
        try{
            Files.createDirectories(logFile.getParent());
            String line = json.writeValueAsString(message) + "\n";
            Files.writeString(logFile, line, CREATE, APPEND);
        } catch (IOException | RuntimeException e) {
            System.err.println("写入会话日志失败（已忽略，会话仍在内存中）：" + e.getMessage());
        }
    }
    public List<Message> readAll() {
        if(logFile == null || !Files.exists(logFile)) {
            return List.of();
        }
        List<Message> messages = new ArrayList<>();
        try{
            for (String line : Files.readAllLines(logFile)) {
                if (line.isBlank()){
                    continue;
                }
                try{
                    messages.add(json.readValue(line, Message.class));
                } catch (Exception e) {
                    System.err.println("跳过损坏的会话日志行：" + e.getMessage());
                }
            }
        } catch (Exception e) {
            System.err.println("读取会话日志失败：" + e.getMessage());
        }
        return messages;
    }
    /** 本存储对应的日志文件；未绑定文件时为 null。 */
    public Path logFile() {
        return logFile;
    }
    /**
     * 把一条消息写成一行 JSON。只写回放要用的字段：类型、文本、工具调用或工具结果。
     * 助手消息额外写入思考模式的 {@code reasoningContent}（非空时），否则恢复会话后再带工具调用
     * 请求思考模式模型会被拒。其余 metadata、media 由消息构造器按类型补回，不必落盘。
     */
    private static final class JsonSerializer extends StdSerializer<Message> {

        private JsonSerializer() {
            super(Message.class);
        }

        @Override
        public void serialize(Message message, JsonGenerator gen, SerializerProvider provider) throws IOException {
            gen.writeStartObject();
            gen.writeStringField("messageType", message.getMessageType().name());
            if (message instanceof UserMessage user) {
                gen.writeStringField("text", user.getText());
            } else if (message instanceof AssistantMessage assistant) {
                writeText(gen, assistant.getText());
                Object reasoning = assistant.getMetadata().get(REASONING_CONTENT);
                if (reasoning instanceof String text && !text.isBlank()) {
                    gen.writeStringField(REASONING_CONTENT, text);
                }
                gen.writeFieldName("toolCalls");
                provider.defaultSerializeValue(
                        assistant.getToolCalls() == null ? List.of() : assistant.getToolCalls(), gen);
            } else if (message instanceof ToolResponseMessage tool) {
                gen.writeFieldName("responses");
                provider.defaultSerializeValue(tool.getResponses(), gen);
            } else {
                throw new IllegalArgumentException("不支持落盘的消息类型：" + message.getMessageType());
            }
            gen.writeEndObject();
        }

        private static void writeText(JsonGenerator gen, String text) throws IOException {
            if (text == null) {
                gen.writeNullField("text");
            } else {
                gen.writeStringField("text", text);
            }
        }
    }
    /** 把一行 JSON 读回对应的 {@link Message}。 */

    private static final class JsonDeserializer extends StdDeserializer<Message> {

        private JsonDeserializer() {
            super(Message.class);
        }

        @Override
        public Message deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            JsonNode node = parser.readValueAsTree();
            String type = node.path("messageType").asText();
            if (MessageType.USER.name().equals(type)) {
                JsonNode text = node.get("text");
                if (text == null || text.isNull()) {
                    throw context.weirdStringException("", UserMessage.class, "用户消息缺少 text");
                }
                return new UserMessage(text.asText());
            }
            if (MessageType.ASSISTANT.name().equals(type)) {
                JsonNode text = node.get("text");
                String content = text == null || text.isNull() ? null : text.asText();
                JsonNode reasoning = node.get(REASONING_CONTENT);
                Map<String, Object> metadata = reasoning == null || reasoning.isNull() || reasoning.asText().isBlank()
                        ? Map.of()
                        : Map.of(REASONING_CONTENT, reasoning.asText());
                return AssistantMessage.builder()
                        .content(content)
                        .properties(metadata)
                        .toolCalls(read(parser, node.get("toolCalls"), TOOL_CALLS))
                        .build();
            }
            if (MessageType.TOOL.name().equals(type)) {
                return ToolResponseMessage.builder()
                        .responses(read(parser, node.get("responses"), TOOL_RESPONSES))
                        .build();
            }
            throw context.weirdStringException(type, Message.class, "未知的 messageType");
        }

        private static <T> List<T> read(JsonParser parser, JsonNode node, TypeReference<List<T>> type) {
            if (node == null || node.isNull() || !node.isArray()) {
                return List.of();
            }
            ObjectMapper mapper = (ObjectMapper) parser.getCodec();
            return mapper.convertValue(node, type);
        }
    }
}
