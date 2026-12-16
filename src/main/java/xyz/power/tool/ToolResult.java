package xyz.power.tool;

import org.springframework.ai.chat.messages.AssistantMessage;

/** 工具执行结果，回填时再转成框架消息。 */
public record ToolResult(String content, boolean error) {
    public static ToolResult ok(String content) { return new ToolResult(content, false); }
    public static ToolResult error(String content) { return new ToolResult(content, true); }
    public static ToolResult denied(AssistantMessage.ToolCall call, String reason) {
        if (reason == null || reason.isBlank()) {
            return error("用户拒绝执行工具 " + call.name());
        }
        return error("用户拒绝执行工具 " + call.name() + "，理由：" + reason);
    }
}
