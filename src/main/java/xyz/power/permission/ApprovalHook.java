package xyz.power.permission;

import org.springframework.ai.chat.messages.AssistantMessage;
import xyz.power.tool.Tool;
import xyz.power.tool.ToolContext;
import xyz.power.tool.hook.PreExecuteHook;

public class ApprovalHook implements PreExecuteHook {
    private final Approver approver;
    public ApprovalHook(Approver approver) {
        this.approver = approver;
    }
    @Override
    public Decision beforeExecute(AssistantMessage.ToolCall call, Tool tool, ToolContext ctx) {
        PermissionState permissions = ctx.permissions();
        // 1) 只读工具（Read/Grep/Glob/TodoWrite/AskUserQuestion）无副作用，直接放行。
        if (tool.isReadOnly()) {
            return Decision.allow();
        }
        if (isWriteTool(tool)) {
            return Decision.allow();
        }
        // 4) 本会话已放行同类操作 → 直接放行。
        //    - Edit/Write：会话已进入"自动接受编辑"
        //    - Bash：该命令前缀已在本会话放行过
        if (permissions.isGranted(call, tool)) {
            return Decision.allow();
        }
        Approval choice = approver.requestApproval(call, tool, ctx);
        switch (choice.kind()) {
            case ALLOW_ONCE:
                return Decision.allow();
            case ALLOW_SESSION:
                permissions.grantSession(call, tool);  // 记入本会话的放行状态
                return Decision.allow();
            case REJECT:
            default:
                return Decision.deny(choice.reason()); // 带回用户填写的原因
        }
    }

    /** 是否文件写入工具（Edit/Write）。记忆写入只走这两个工具（Bash 等不参与记忆放行判断）。 */
    private static boolean isWriteTool(Tool tool) {
        String name = tool.name();
        return "Edit".equals(name) || "Write".equals(name);
    }
}
