package xyz.power.context;

import org.springframework.ai.chat.messages.Message;
import xyz.power.session.Session;

import java.util.ArrayList;
import java.util.List;

/** 组装上下文。 */
public class ContextAssembler {
    private final List<AssemblyStage> stages;

    public ContextAssembler(List<AssemblyStage> stages) {
        this.stages = stages;
    }

    public List<Message> assemble(Session session) {
        List<Message> messages = new ArrayList<>();
        for (AssemblyStage stage : stages) {
            stage.contribute(messages, session);
        }
        return messages;
    }
}
