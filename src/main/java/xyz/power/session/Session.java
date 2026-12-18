package xyz.power.session;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import xyz.power.tool.ToolResult;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 保存会话消息历史和工作目录。
 */
public class Session {
    // M1
    private final Path workingPath;
    private final List<Message> history = new ArrayList<>();
    // M2
    private final WorkspaceState workspace = new WorkspaceState();
    public Session() {
        this(Path.of("").toAbsolutePath());
    }
    public Session(Path workingPath) {
        this.workingPath = workingPath;
    }
    public Path workingPath() {
        return workingPath;
    }
    public WorkspaceState workspace() {
        return workspace;
    }

    public void appendUserMessage(String text) {
        history.add(new UserMessage(text));
    }

    public void appendAssistant(AssistantMessage message) {
        history.add(message);
    }

    public void appendToolResult(AssistantMessage.ToolCall call, ToolResult result) {
        history.add(toToolResponse(call, result));
    }

    public static ToolResponseMessage toToolResponse(AssistantMessage.ToolCall call, ToolResult result) {
        return ToolResponseMessage.builder()
                .responses(
                        List.of(
                                new ToolResponseMessage.ToolResponse(call.id(), call.name(), result.content()))
                ).build();
    }

    public List<Message> history() {
        return List.copyOf(history);
    }

    public void clear() {
        history.clear();
    }

    public int size() {
        return history.size();
    }
}
