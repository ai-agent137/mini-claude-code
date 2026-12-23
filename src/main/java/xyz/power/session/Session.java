package xyz.power.session;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import xyz.power.permission.PermissionState;
import xyz.power.persistence.SessionStore;
import xyz.power.persistence.TodoSnapshotStore;
import xyz.power.tool.ToolResult;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 保存会话消息历史和工作目录。
 */
public class Session {
    // M1
    private final Path workingDir;
    private final List<Message> history = new ArrayList<>();
    // M2
    private final WorkspaceState workspace = new WorkspaceState();
    PermissionState permissions = new PermissionState();
    // M4
    private String sessionId;
    private SessionStore store = SessionStore.disabled();
    private TodoSnapshotStore todoStore = TodoSnapshotStore.disabled();
    private final TodoList todos = new TodoList();


    public Session() {
        this(Path.of("").toAbsolutePath());
    }
    public Session(Path workingDir) {
        this.workingDir = workingDir;
    }
    public Path workingDir() {
        return workingDir;
    }

    /** 本次会话的标识（UUID）；未接入持久化时为 null。 */
    public String sessionId() {
        return sessionId;
    }

    /** 本会话的放行状态（会话级权限，经 ToolContext 下发给审批钩子）。 */
    public PermissionState permissions() {
        return permissions;
    }
    public WorkspaceState workspace() {
        return workspace;
    }

    public void appendUserMessage(String text) {
        UserMessage message = new UserMessage(text);
        history.add(message);
        store.append(message);
    }

    public void appendAssistant(AssistantMessage message) {
        history.add(message);
        store.append(message);
    }

    public void appendToolResult(ToolResponseMessage message) {
        history.add(message);
        store.append(message);
    }
    public void writeTodoSnapshot() {
        todoStore.write(todos.items());
    }
    /**
     * 接入/切换持久化 sink（M4）。
     *
     * <p>用于三处：① 启动时注入本次会话的日志与快照；② {@code /clear} 时切到新的 sessionId 与新文件
     * （旧日志留在磁盘、仍可 {@code /resume}）；③ {@code /resume} 时绑定到被恢复的那个文件，
     * 让后续新消息继续追加到同一个 .jsonl。
     */
    public void attachPersistence(String sessionId, SessionStore store, TodoSnapshotStore todoStore) {
        this.sessionId = sessionId;
        this.store = store == null ? SessionStore.disabled() : store;
        this.todoStore = todoStore == null ? TodoSnapshotStore.disabled() : todoStore;
    }

    public ToolResponseMessage toToolResponse(AssistantMessage.ToolCall call, ToolResult result) {
        return ToolResponseMessage.builder()
                .responses(
                        List.of(
                                new ToolResponseMessage.ToolResponse(call.id(), call.name(), result.content()))
                ).build();
    }
    /** 回放待办（M4）：用快照里的最新态整体替换当前待办。 */
    public void restoreTodos(List<TodoItem> items) {
        todos.replace(items);
    }
    /**
     * 回放：把日志里读出的一条消息放回历史。
     *
     * <p>与 {@code append*} 的区别：这里<b>只改内存、不写 sink</b>。消息本就是从日志读出来的，
     * 再 append 一遍会重复。
     */
    public void replay(Message message) {
        history.add(message);
    }
    /** 本会话的待办清单（工作状态）。 */
    public TodoList todos() {
        return todos;
    }

    public List<Message> history() {
        return List.copyOf(history);
    }

    public void clear() {
        history.clear();
        todos.clear();
        permissions = new PermissionState();
    }

    public int size() {
        return history.size();
    }
}
