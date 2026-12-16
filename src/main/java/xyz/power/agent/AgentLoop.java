package xyz.power.agent;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import xyz.power.cli.Renderer;
import xyz.power.config.MccConfig;
import xyz.power.context.ContextAssembler;
import xyz.power.model.ModelClient;
import xyz.power.persistence.SessionStore;
import xyz.power.session.Session;
import xyz.power.tool.ToolRegistry;
import xyz.power.tool.hook.HookChain;

import java.util.List;

/** 控制决策、行动、观察的循环。 */
public class AgentLoop {
    private final ModelClient modelClient;
    private final ContextAssembler assembler;
    private final ToolRegistry registry;
    private final HookChain hookChain;
    private final Renderer renderer;
    private final MccConfig config;

    public AgentLoop(
            ModelClient modelClient,
            ContextAssembler assembler,
            ToolRegistry registry,
            HookChain hookChain,
            Renderer renderer,
            MccConfig config
    ) {
        this.modelClient = modelClient;
        this.assembler = assembler;
        this.registry = registry;
        this.hookChain = hookChain;
        this.renderer = renderer;
        this.config = config;
    }

    public void run(Session session) {
        int step = 0;
        while (true) {
            // 边界控制
            if(step++ >= config.maxSteps()) {
                renderer.warn("已达到最大步数，停止本轮任务");
                return;
            }
            // 1、组装上下文
            List<Message> messages = assembler.assemble(session);
            // 2、调用大模型
            AssistantMessage assistantMessage = modelClient.call(messages, registry.all());
            session.appendAssistant(assistantMessage);

            List<AssistantMessage.ToolCall> calls = assistantMessage.getToolCalls();
            // 3、没有工具调用，这是最终结果
            if(calls.isEmpty()) {
                renderReasoning(assistantMessage);
                renderer.finalAnswer(assistantMessage.getText());
                return;
            }

            renderReasoning(assistantMessage);
            if(assistantMessage.getText() != null && !assistantMessage.getText().isBlank()) {
            }


        }
    }
    // 显示思考过程
    private void renderReasoning(AssistantMessage message) {
        Object reasoning = message.getMetadata().get(SessionStore.REASONING_CONTENT);
        if(reasoning instanceof String text) {
            renderer.reasoning(text);
        }
    }
}
