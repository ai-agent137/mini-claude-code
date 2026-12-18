package xyz.power;

import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;
import xyz.power.agent.AgentLoop;
import xyz.power.cli.Renderer;
import xyz.power.cli.Repl;
import xyz.power.config.ConfigLoader;
import xyz.power.config.MccConfig;
import xyz.power.context.ContextAssembler;
import xyz.power.context.HistoryStage;
import xyz.power.context.SystemPrompt;
import xyz.power.context.SystemPromptStage;
import xyz.power.model.ModelClient;
import xyz.power.session.Session;
import xyz.power.tool.ToolRegistry;
import xyz.power.tool.builtin.*;
import xyz.power.tool.hook.HookChain;

import java.io.IOException;
import java.util.List;

/** 程序入口，装配各组件并启动 REPL 会话。 */
public class MccApplication {
    public static void main(String[] args) {
        // 1、加载配置
        MccConfig config = new ConfigLoader().load();
        if (config.apiKey == null || config.apiKey.isBlank()) {
            System.err.println("缺少 OPENAI_API_KEY，请在 .env 或系统环境变量中设置 API 密钥。");
            System.exit(1);
        }
        if (config.model == null || config.model.isBlank()) {
            System.err.println("缺少 OPENAI_MODEL，请在 .env 或系统环境变量中设置模型名称。");
            System.exit(1);
        }
        // 2、模型调用
        ModelClient modelClient = new ModelClient(config);
        //3、工具调用
        ToolRegistry registry = new ToolRegistry();
        registry.register(new ReadTool());
        registry.register(new GlobTool());
        registry.register(new GrepTool());
        registry.register(new EditTool());
        registry.register(new WriteTool());
        // 4、空钩子链
        HookChain hookChain = new HookChain(List.of());
        // 5、上下文组装
        ContextAssembler assembler = new ContextAssembler(List.of(
                new SystemPromptStage(SystemPrompt.TEXT),
                new HistoryStage()
        ));
        // 6、回话状态
        Session session = new Session();
        // 7、终端渲染
        Renderer renderer = new Renderer();

        // 8、agent循环
        AgentLoop agentLoop = new AgentLoop(
                modelClient,assembler,registry,hookChain,renderer,config
        );
        // cli用户交互
        Terminal terminal;
        try {
            terminal = TerminalBuilder.builder().system(true).build();
        } catch (IOException e) {
            System.err.println("初始化终端失败：" + e.getMessage());
            return;
        }
        Repl  repl = new Repl(config, session,agentLoop,renderer, terminal);
        repl.start();
    }
}
