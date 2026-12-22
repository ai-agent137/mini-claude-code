package xyz.power.cli;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.chat.messages.AssistantMessage;
import xyz.power.agent.CancelToken;
import xyz.power.permission.Approval;
import xyz.power.permission.Approver;
import xyz.power.tool.Tool;
import xyz.power.tool.ToolCallHelper;
import xyz.power.tool.ToolContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class CliApprover implements Approver {
    private final CardPrompter prompter;
    private final CancelToken cancelToken;
    public CliApprover(CardPrompter prompter, CancelToken cancelToken) {
        this.prompter = prompter;
        this.cancelToken = cancelToken;
    }
    @Override
    public Approval requestApproval(AssistantMessage.ToolCall call, Tool tool, ToolContext ctx) {
        List<String> options = List.of("允许", sessionOptionLabel(tool, call, ctx), "拒绝，并说明原因");
        int idx = prompter.select(buildPreview(call, tool), buildTitle(call, tool), options);

        if (idx < 0) {                 // Ctrl-C / Ctrl-D：取消整个任务
            cancelToken.cancel();
            return Approval.reject("用户取消了本次任务。");
        }
        if (idx == 0) {
            return Approval.allowOnce();
        }
        if (idx == 1) {
            return Approval.allowSession();
        }
        // idx == 2：拒绝并说明原因。
        String reason = prompter.readLine("  拒绝原因（告诉 Agent 换个做法，直接回车可跳过）> ");
        if (reason == null) {          // Ctrl-C/Ctrl-D：也按取消处理
            cancelToken.cancel();
            return Approval.reject("用户取消了本次任务。");
        }
        reason = reason.strip();
        return Approval.reject(reason.isEmpty() ? "用户拒绝了这次操作，未说明具体原因。" : reason);
    }
    /** "本会话内放行同类"选项的文案，按工具类型把放行范围写清楚。 */
    private static String sessionOptionLabel(Tool tool, AssistantMessage.ToolCall call, ToolContext ctx) {
        String name = tool.name();
        if ("Bash".equals(name)) {
            String prefix = ctx.permissions().bashPrefix(call);
            return "允许，本会话内的所有 " + prefix + " 命令不再询问";
        }
        // Edit / Write 及其它写操作。
        return "允许，本会话内的所有文件修改不再询问";
    }
    /** 卡片预览：改文件给出 diff 片段，Bash 给出将执行的命令。 */
    private static List<String> buildPreview(AssistantMessage.ToolCall call, Tool tool) {
        String name = tool.name();
        switch (name) {
            case "Edit": {
                List<String> lines = new ArrayList<>();
                lines.add("变更预览：" + ToolCallHelper.getString(call, "file_path", ""));
                for (String l : splitFew(ToolCallHelper.getString(call, "old_string", ""), 3)) {
                    lines.add("- " + l);
                }
                for (String l : splitFew(ToolCallHelper.getString(call, "new_string", ""), 3)) {
                    lines.add("+ " + l);
                }
                return lines;
            }
            case "Write": {
                List<String> lines = new ArrayList<>();
                lines.add("写入预览：" + ToolCallHelper.getString(call, "file_path", ""));
                for (String l : splitFew(ToolCallHelper.getString(call, "content", ""), 4)) {
                    lines.add("  " + l);
                }
                return lines;
            }
            case "Bash": {
                List<String> lines = new ArrayList<>();
                lines.add("$ " + ToolCallHelper.getString(call, "command", ""));
                String desc = ToolCallHelper.getString(call, "description", "");
                if (!desc.isBlank()) {
                    lines.add("# " + desc);
                }
                return lines;
            }
            default:
                return List.of();
        }
    }
    /** 卡片标题：问"准不准这么做"。 */
    private static String buildTitle(AssistantMessage.ToolCall call, Tool tool)  {
        String name = tool.name();
        String argumentsJson = ToolCallHelper.getString(call, "arguments", "");
        ObjectMapper mapper = new ObjectMapper();
        Map<String, Object> argObj = Map.of();
        try{
            argObj = mapper.readValue(argumentsJson, new TypeReference<>() {});
        }catch (JsonProcessingException e ) {
            
        }
        switch (name) {
            case "Edit":
                return "对 " + fileName(ToolCallHelper.getString(call, "file_path", "")) + " 应用此修改？";
            case "Write":
                return "写入 " + fileName(ToolCallHelper.getString(call, "file_path", "")) + "？";
            case "Bash":
                return "执行命令 " + (argObj.get("command") == null ? "" : argObj.get("command").toString()) ;
            default:
                return "执行 " + name + "？";
        }
    }
    /** 取路径最后一段作为显示名，路径为空时原样返回。 */
    private static String fileName(String path) {
        if (path == null || path.isBlank()) {
            return "(未指定文件)";
        }
        int slash = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));
        return slash < 0 ? path : path.substring(slash + 1);
    }
    /** 取文本的前 n 行（用于预览，避免刷屏）。 */
    private static List<String> splitFew(String text, int n) {
        if (text == null || text.isEmpty()) {
            return List.of();
        }
        String[] all = text.split("\n", -1);
        List<String> out = new ArrayList<>();
        for (int i = 0; i < Math.min(all.length, n); i++) {
            out.add(all[i]);
        }
        if (all.length > n) {
            out.add("…（共 " + all.length + " 行）");
        }
        return out;
    }
}
