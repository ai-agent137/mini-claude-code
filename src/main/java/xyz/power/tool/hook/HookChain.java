package xyz.power.tool.hook;

import org.springframework.ai.chat.messages.AssistantMessage;
import xyz.power.tool.Tool;
import xyz.power.tool.ToolContext;

import java.util.List;

/** 按顺序执行钩子，放行或拒绝工具调用。 */
public class HookChain {
    private List<PreExecuteHook> hooks;
    public  HookChain(List<PreExecuteHook> hooks) {
        this.hooks = hooks;
    }
    public PreExecuteHook.Decision beforeExecute(AssistantMessage.ToolCall call, Tool tool, ToolContext ctx) {
        for(PreExecuteHook hook: hooks) {
            PreExecuteHook.Decision d = hook.beforeExecute(call,tool, ctx);
            if(!d.allowed()) {return d;} // 返回失败原因
        }
        return PreExecuteHook.Decision.allow();
    }

}
