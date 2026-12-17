package xyz.power.tool;

import java.nio.file.Path;

/** 工具执行所需的上下文，包括工作目录等。 */
public record ToolContext(
        Path workingDir
) {
}
