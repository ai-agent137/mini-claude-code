package xyz.power.context;

import org.springframework.ai.chat.messages.Message;
import xyz.power.session.Session;

import java.util.List;

/** 组装会话历史。 */
public class HistoryStage implements AssemblyStage {
    @Override
    public void contribute(List<Message> messages, Session session) {
        messages.addAll(session.history());
    }
}
