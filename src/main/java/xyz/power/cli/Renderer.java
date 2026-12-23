package xyz.power.cli;

import org.springframework.ai.chat.messages.AssistantMessage;
import xyz.power.session.TodoItem;
import xyz.power.tool.ToolCallHelper;
import xyz.power.tool.ToolResult;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** 把 Agent 的每一步渲染成终端文本（⏺ / ⎿）。 */
public class Renderer {
    // ANSI 颜色：把"工具调用过程"整体调暗（灰），把"最终答复"用高亮绿色加粗，
    // 让用户一眼区分"中间过程"与"给我的结果"。设置环境变量 NO_COLOR 可关闭上色。
    private static final boolean COLOR = System.getenv("NO_COLOR") == null;
    private static final String DOT = "⏺";
    private static final String INDENT = "    "; // 结果后续行的对齐缩进（与首行 ⎿ 之后对齐）
    private static final String DIM = "\u001B[2m";          // 暗淡（工具过程）
    private static final String RESET = "\u001B[0m";
    private static final String GREEN_BOLD = "\u001B[1;32m"; // 绿色加粗（最终答复标记）
    private static final String BOLD = "\u001B[1m";
    private static final String BRANCH = "  ⎿ "; // 结果首行的分支标记// 加粗（最终答复正文）
    private static String dim(String s) {
        return COLOR ? DIM + s + RESET : s;

    }
    /**
     * 渲染"已中断"（M3 Ctrl-C 取消）。只简短打印一行。
     * 取消不是错误：会话历史、待办、已应用改动都保留，用户可调整需求继续。
     */
    public void interrupted() {
        System.out.println(dim(BRANCH + "Interrupted by user（已中断）"));
        System.out.println();
    }
    /** 打印启动横幅。 */
    public void banner(String version, String model, String projectDir) {
        System.out.println("mini Claude Code " + version + "  ·  模型：" + model + "  ·  项目：" + projectDir);
        System.out.println("输入你的需求，/help 查看命令，/exit 退出。");
        System.out.println();
    }
    private static String finalMark() {
        return COLOR ? GREEN_BOLD + DOT + RESET : DOT;
    }
    private static String bold(String s) {
        return COLOR ? BOLD + s + RESET : s;
    }
    public void warn(String msg) {
        System.err.println(msg);
    }
    private String summarizeArgs(Map<String, Object> args) {
        if(args == null || args.isEmpty()) {
            return "";
        }
        String joined = args.entrySet()
                .stream()
                .map(m -> m.getKey() + "=" + m.getValue())
                .collect(Collectors.joining(","));
        return joined.length() > 120 ? joined.substring(0, 120) + "..." : joined;
    }
    /** 渲染模型在调用工具前的说明性文字（属于中间过程，调暗显示）。 */
    public void thought(String text) {
        System.out.println(dim(DOT + " " + text.strip()));
    }
    /** 渲染一次工具调用：⏺ 工具名(参数摘要)（中间过程，调暗显示）。 */
    public void toolUse(AssistantMessage.ToolCall call) {
        System.out.println(dim(DOT + " " + call.name() + "(" + summarizeArgs(ToolCallHelper.arguments(call)) + ")"));
    }
    /**
     * 渲染待办清单（给人看的那份）。
     *
     * <p>与回填给模型的短回执分开：模型只需要知道"更新了几项"，人需要看到完整清单。
     * 已完成用暗色划掉视觉权重，进行中用高亮标记，一眼能看出进度。
     */
    public void todoList(List<TodoItem> items) {
        if (items == null || items.isEmpty()) {
            return;
        }
        for (TodoItem item : items) {
            switch (item.status()) {
                case COMPLETED -> System.out.println(dim(INDENT + "☑ " + item.content()));
                case IN_PROGRESS -> System.out.println(INDENT + "▶ " + bold(item.activeForm()));
                default -> System.out.println(INDENT + "☐ " + item.content());
            }
        }
    }
    public void resumed(int messageCount, List<TodoItem> todos) {
        StringBuilder header = new StringBuilder("已恢复会话（" + messageCount + " 条消息）");
        if (todos != null && !todos.isEmpty()) {
            header.append(" · 待办 ").append(todos.size()).append(" 项：");
        }
        System.out.println(dim(BRANCH + header));
        todoList(todos);
        System.out.println();
    }
    /**
     * 渲染一次工具结果：仅首行带 ⎿ 分支标记，后续行用空格对齐缩进。
     * 中间过程，调暗显示；只显示前几行，避免刷屏。
     */
    public void toolResult(ToolResult result) {
        // 只去尾部空白：保留首行前导空格（如 cat -n 的右对齐行号），否则首行会与后续行错位。
        String content = result.content() == null ? "" : result.content().stripTrailing();
        String[] lines = content.split("\n", -1);
        int show = Math.min(lines.length, 6);
        for (int i = 0; i < show; i++) {
            String prefix = (i == 0) ? BRANCH : INDENT;
            System.out.println(dim(prefix + lines[i]));
        }
        if (lines.length > show) {
            System.out.println(dim(INDENT + "…（共 " + lines.length + " 行）"));
        }
    }
    /**
     * 渲染思考模式的思维链（{@code reasoning_content}）。中间过程，调暗显示，和正文、最终答复分开。
     * 空白则不输出。
     */
    public void reasoning(String text) {
        if (text == null || text.isBlank()) {
            return;
        }
        String[] lines = text.strip().split("\n", -1);
        if (lines.length == 1) {
            System.out.println(dim(DOT + " 思考：" + lines[0]));
            return;
        }
        System.out.println(dim(DOT + " 思考"));
        for (String line : lines) {
            System.out.println(dim(INDENT + line));
        }
    }
    public void finalAnswer(String text) {
        System.out.println();
        System.out.println(finalMark() + " " + bold(text == null ? "" : text.strip()));
        System.out.println();
    }

    /** 打印一行普通信息（供斜杠命令使用）。 */
    public void info(String message) {
        System.out.println(message);
    }
}
