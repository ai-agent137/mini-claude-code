package xyz.power.memory;

import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import xyz.power.context.AssemblyStage;
import xyz.power.session.Session;

import java.util.List;

public class MemoryStage implements AssemblyStage {
    private final AgentMemory agentMemory;
    private final AutoMemory autoMemory;

    public MemoryStage(AgentMemory agentMemory, AutoMemory autoMemory) {
        this.agentMemory = agentMemory;
        this.autoMemory = autoMemory;
    }
    @Override
    public void contribute(List<Message> messages, Session session) {
        StringBuilder sb = new StringBuilder();
        // AGENT.md
        agentMemory.load().ifPresent(text ->
                sb.append("# 项目约定AGENT.md）\n\n").append(text).append("\n\n"));
        // 记忆系统行为说明
        sb.append(MemoryPromptText.behavioralGuide(autoMemory.dir())).append("\n\n");

        // 3) MEMORY.md 索引
        autoMemory.readMemoryIndex().ifPresentOrElse(
                index -> sb.append("## MEMORY.md\n\n").append(index),
                () -> sb.append("## MEMORY.md\n\n你的 MEMORY.md 目前为空。新保存的记忆会出现在这里。")
                );
        messages.add(new SystemMessage(sb.toString()));
    }
}
