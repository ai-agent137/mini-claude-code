package xyz.power.context;

import org.springframework.ai.chat.messages.Message;
import xyz.power.session.Session;

import java.util.List;

/** 有序、可插入的上下文组装阶段。 */
public interface AssemblyStage {
    void contribute(List<Message> messages, Session session);
}
