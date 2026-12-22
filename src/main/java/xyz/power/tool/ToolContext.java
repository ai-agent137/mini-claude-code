package xyz.power.tool;

import xyz.power.agent.CancelToken;
import xyz.power.permission.PermissionState;
import xyz.power.session.TodoList;
import xyz.power.session.WorkspaceState;

import java.nio.file.Path;

/** 工具执行所需的上下文，包括工作目录等。 */
public record ToolContext(
        Path workingDir,
        WorkspaceState workspace,
        long baseTimeoutMs,
        boolean sandbox,
        CancelToken cancelToken,
        TodoList todos,
        PermissionState permissions
) {

}
