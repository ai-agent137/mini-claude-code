package xyz.power.tool;

/** 工具执行结果，回填时再转成框架消息。 */
public record ToolResult(String content, boolean error) {
    public static ToolResult ok(String content) { return new ToolResult(content, true);}
    public static ToolResult error(String content) { return new ToolResult(content, false);}
}
