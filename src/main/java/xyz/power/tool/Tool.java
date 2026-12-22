package xyz.power.tool;

import org.springframework.ai.chat.messages.AssistantMessage;

import java.util.Map;

/** 工具接口。 */
public interface Tool {
    String name();
    String description();
    Map<String, Object> paramsSchema();
    boolean isReadOnly();
    boolean isConcurrencySafe(); // 是否并行
    ToolResult execute(AssistantMessage.ToolCall call, ToolContext context);

    // M6才用到
    default int maxResultChars() {
        return 50_000;
    }
}
