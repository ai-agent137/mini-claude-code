package xyz.power.agent;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import xyz.power.cli.Renderer;
import xyz.power.config.MccConfig;
import xyz.power.context.ContextAssembler;
import xyz.power.model.ModelClient;
import xyz.power.persistence.SessionStore;
import xyz.power.session.Session;
import xyz.power.tool.Tool;
import xyz.power.tool.ToolContext;
import xyz.power.tool.ToolRegistry;
import xyz.power.tool.ToolResult;
import xyz.power.tool.builtin.TodoWriteTool;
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
    private final CancelToken cancelToken;
    private final ToolScheduler scheduler;

    public AgentLoop(
            ModelClient modelClient,
            ContextAssembler assembler,
            ToolRegistry registry,
            HookChain hookChain,
            Renderer renderer,
            MccConfig config,
            CancelToken cancelToken

    ) {
        this.modelClient = modelClient;
        this.assembler = assembler;
        this.registry = registry;
        this.hookChain = hookChain;
        this.renderer = renderer;
        this.config = config;
        this.cancelToken = cancelToken;
        this.scheduler = new ToolScheduler(registry, hookChain);
    }

    public void run(Session session) {
        int step = 0;
        ToolContext toolContext = new ToolContext(
                session.workingDir(),
                session.workspace(),
                config.bashTimeoutMs(),
                config.sandbox(),
                cancelToken,
                session.todos(),
                session.permissions()
        );
        while (true) {
            // 检查点①：循环顶部查取消信号（Ctrl-C）。命中则安全停下、保留会话状态。
            if (isCancelled()) {
                renderer.interrupted();
                return;
            }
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
            // 检查点②：模型返回后、派发工具前再查一次取消。
            //   若本轮不含工具调用，直接停下即可（历史合法）。若含工具调用，则不在此处 return——
            //   交给调度器：它发现已取消后会把这批调用全部标记为"未执行"并回填，保证助手的 tool_calls
            //   都有对应的工具响应，取消后继续对话时请求体才完整。随后由检查点①停下。
            if (isCancelled() && calls.isEmpty()) {
                renderer.interrupted();
                return;
            }

            // 3、没有工具调用，这是最终结果
            if(calls.isEmpty()) {
                renderReasoning(assistantMessage);
                renderer.finalAnswer(assistantMessage.getText());
                return;
            }

            renderReasoning(assistantMessage);
            if(assistantMessage.getText() != null && !assistantMessage.getText().isBlank()) {
                renderer.thought(assistantMessage.getText());
            }
            // 工具调用
            List<ToolResult> results =scheduler.execute(calls,toolContext);
            for(int i = 0; i < calls.size(); i++) {
                AssistantMessage.ToolCall call = calls.get(i);
                ToolResult result = results.get(i);
                renderer.toolUse(call);
                renderer.toolResult(result);
                ToolResponseMessage toolResponseMessage = session.toToolResponse(call,result);
                session.appendToolResult(toolResponseMessage); // 回填为观察（大结果已是预览+路径，完整原文在 tool-results/）
                // 清单只回填给模型一句短回执，完整的勾选清单在这里单独渲染给人看。
                if (TodoWriteTool.NAME.equals(call.name()) && !result.error()) {
                    renderer.todoList(session.todos().items());
                    session.writeTodoSnapshot();
                }
            }
//            for(AssistantMessage.ToolCall call: calls) {
//                renderer.toolUse(call);
//                Tool tool = registry.find(call.name()).orElse(null);
//                if(tool == null) {
//                    ToolResult unknow = ToolResult.error("未知工具" + call.name());
//                    session.appendToolResult(call, unknow);
//                    continue;
//                }
//                // 执行钩子
//                var decision = hookChain.beforeExecute(call, tool, toolContext);
//                if (!decision.allowed()) {
//                    session.appendToolResult(call, ToolResult.denied(call, decision.reason()));
//                    continue;
//                }
//                // 执行工具
//                ToolResult result = safeExecute(tool, call, toolContext);
//                renderer.toolResult(result);
//                session.appendToolResult(call, result);
//            }
        }
    }

//    private ToolResult safeExecute(Tool tool, AssistantMessage.ToolCall call, ToolContext context) {
//        try {
//            ToolResult result = tool.execute(call, context);
//            if (result == null || result.content() == null) {
//                return ToolResult.error("工具 " + call.name() + " 未返回结果");
//            }
//            return result;
//        } catch (RuntimeException e) {
//            String reason = e.getMessage();
//            if (reason == null || reason.isBlank()) {
//                reason = e.getClass().getSimpleName();
//            }
//            return ToolResult.error("工具 " + call.name() + " 执行失败：" + reason);
//        }
//    }

    /** 是否已被取消（cancelToken 可能为 null，保持对不带取消场景的兼容）。 */
    private boolean isCancelled() {
        return cancelToken != null && cancelToken.isCancelled();
    }
    // 显示思考过程
    private void renderReasoning(AssistantMessage message) {
        Object reasoning = message.getMetadata().get(SessionStore.REASONING_CONTENT);
        if(reasoning instanceof String text) {
            renderer.reasoning(text);
        }
    }
}
