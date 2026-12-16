package xyz.power.tool.hook;

import org.springframework.ai.chat.messages.AssistantMessage;
import xyz.power.tool.Tool;
import xyz.power.tool.ToolContext;

/** 执行前钩子接口（M1 空实现，M3/M8 挂载）。 */
public interface PreExecuteHook {
    /**
     * 在执行工具前判断是否放行。
     *
     * @param call 即将执行的工具调用
     * @param tool 对应的工具实现
     * @param ctx  工具执行上下文
     * @return 放行或拒绝的决定（拒绝时可携带原因）
     */
    Decision beforeExecute(AssistantMessage.ToolCall call, Tool tool, ToolContext ctx);
    public record Decision(boolean allowed, String reason){
        public static Decision allow() {
            return new Decision(true, "放行");
        }
        /** 拒绝，并带回原因（回填给模型）。 */
        public static Decision deny(String reason) {
            return new Decision(false, reason);
        }
    }

}
