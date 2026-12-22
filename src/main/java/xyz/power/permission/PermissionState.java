package xyz.power.permission;

import org.springframework.ai.chat.messages.AssistantMessage;
import xyz.power.tool.Tool;
import xyz.power.tool.ToolCallHelper;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class PermissionState {
    private volatile boolean acceptEdits = false;

    private final Set<String> allowedBashPrefixes = ConcurrentHashMap.newKeySet();
    /** 会话是否已进入"自动接受编辑"（供卡片/测试查询）。 */
    public boolean acceptEdits() {
        return acceptEdits;
    }
    /** 该工具调用本会话是否已被放行。 */
    public boolean isGranted(AssistantMessage.ToolCall call, Tool tool) {
        if (isFileEdit(tool)) {              // Edit / Write
            return acceptEdits;
        }
        if (isBash(tool)) {                  // Bash：按命令前缀判断
            return allowedBashPrefixes.contains(bashPrefix(call));
        }
        return false;
    }
    /** 用户选了"本会话内不再询问同类"时记入放行。 */
    public void grantSession(AssistantMessage.ToolCall call, Tool tool) {
        if (isFileEdit(tool)) {
            acceptEdits = true;                        // 整个会话的文件修改都放行
        } else if (isBash(tool)) {
            allowedBashPrefixes.add(bashPrefix(call)); // 该前缀的命令都放行
        }
    }

    /** 取命令前缀：简化为命令的第一个词（如 "mvn -q test" → "mvn"）。 */
    public String bashPrefix(AssistantMessage.ToolCall call) {
        String cmd = ToolCallHelper.getString(call, "command", "").trim();
        if (cmd.isEmpty()) {
            return "";
        }
        int sp = cmd.indexOf(' ');
        return sp < 0 ? cmd : cmd.substring(0, sp);
    }
    /** 是否文件修改工具（Edit / Write）。 */
    private static boolean isFileEdit(Tool tool) {
        String name = tool.name();
        return "Edit".equals(name) || "Write".equals(name);
    }
    /** 是否 Bash 工具。 */
    private static boolean isBash(Tool tool) {
        return "Bash".equals(tool.name());
    }

}
