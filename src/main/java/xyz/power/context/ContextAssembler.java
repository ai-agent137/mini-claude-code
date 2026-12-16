package xyz.power.context;

import org.springframework.ai.chat.messages.Message;
import xyz.power.session.Session;

import java.util.List;

/** 组装上下文。 */
public class ContextAssembler {
    public List<Message> assemble(Session session) {
        return session.history();
    }
}
