package xyz.power.cli.command;

public interface SlashCommand {
    /** 命令名，不含前导斜杠（如 "help"）。 */
    String name();

    /** 一句话说明，供 /help 展示。 */
    String description();

    /**
     * 执行命令。
     *
     * @param args 命令后面的参数文本（可能为空）
     * @return true 表示要退出程序
     */
    boolean run(String args);
}
