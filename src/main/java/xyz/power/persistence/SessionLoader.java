package xyz.power.persistence;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import xyz.power.session.Session;
import xyz.power.session.TodoItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class SessionLoader {
    public record Result(int messageCount, List<TodoItem> todos) {}
    public Result restore(Session session, String sessionId, SessionStore store, TodoSnapshotStore todoStore) {
        List<Message> messages = dropDanglingToolCalls(store.readAll());
        if (messages.isEmpty()) {
            return new Result(0, List.of());
        }
        session.clear();
        session.attachPersistence(sessionId,store, todoStore);
        for (Message message : messages) {
            session.replay(message);
        }
        List<TodoItem> todos = todoStore.read();
        session.restoreTodos(todos);
        return new Result(session.size(), todos);
    }
    public List<Message> dropDanglingToolCalls(List<Message> messages) {
        Set<String> resolved = messages.stream()
                .filter(message -> message instanceof ToolResponseMessage)
                .flatMap(message -> ((ToolResponseMessage) message).getResponses().stream())
                .map(ToolResponseMessage.ToolResponse::id)
                .collect(Collectors.toSet());

        List<Message> cleaned = new ArrayList<>();

        for (Message message : messages) {
            if (message instanceof AssistantMessage assistant) {
                List<AssistantMessage.ToolCall> calls =
                        assistant.getToolCalls() == null ? List.of(): assistant.getToolCalls();
                List<AssistantMessage.ToolCall> kept = calls.stream()
                        .filter(call -> resolved.contains(call.id()))
                        .toList();
                // 工具调用全被摘掉、又没有文本 → 整条助手消息丢弃
                if (kept.isEmpty() && (assistant.getText() == null || assistant.getText().isBlank())) {
                    continue;
                }
                // 调用被摘掉一部分时，换一条只带剩余调用的助手消息；没摘则原样保留
                if (kept.size() == calls.size()) {
                    cleaned.add(assistant);
                } else {
                    // 保留 metadata：里面有思考模式的 reasoningContent，丢掉后恢复的工具调用轮次回传会被拒。
                    cleaned.add(AssistantMessage.builder()
                            .content(assistant.getText() == null ? "" : assistant.getText())
                            .properties(assistant.getMetadata())
                            .toolCalls(kept)
                            .build());
                }

            }else {
                cleaned.add(message);
            }
        }
        return cleaned;
    }
}
