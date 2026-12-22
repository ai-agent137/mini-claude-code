package xyz.power.permission;

import org.springframework.ai.chat.messages.AssistantMessage;
import xyz.power.tool.Tool;
import xyz.power.tool.ToolContext;

public interface Approver {
    Approval requestApproval(AssistantMessage.ToolCall call, Tool tool, ToolContext context);
}
