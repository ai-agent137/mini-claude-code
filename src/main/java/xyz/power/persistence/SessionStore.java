package xyz.power.persistence;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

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
}
