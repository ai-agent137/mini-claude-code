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
    /**
     * 构造一个"已取消/未执行"结果（M3 Ctrl-C 取消时用）。
     *
     * <p>取消不是错误，但仍作为观察回填以保持会话历史合法（每个工具调用都要有对应的工具响应，
     * 否则取消后继续对话时请求体会不完整）。标记为非错误，循环会在安全检查点停下。
     */
    public static ToolResult cancelled() {
        return new ToolResult("已被用户中断（Ctrl-C），未执行。", false);
    }

}
