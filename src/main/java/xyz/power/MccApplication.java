package xyz.power;

import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;
import xyz.power.agent.AgentLoop;
import xyz.power.agent.CancelToken;
import xyz.power.ask.QuestionAsker;
import xyz.power.cli.*;
import xyz.power.config.ConfigLoader;
import xyz.power.config.MccConfig;
import xyz.power.context.ContextAssembler;
import xyz.power.context.HistoryStage;
import xyz.power.context.SystemPrompt;
import xyz.power.context.SystemPromptStage;
import xyz.power.model.ModelClient;
import xyz.power.permission.ApprovalHook;
import xyz.power.permission.Approver;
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

        // 2、模型调用
        ModelClient modelClient = new ModelClient(config);

        // 人机交互部件
        Terminal terminal;
        try{
            terminal = TerminalBuilder.builder().system(true).build();
        }catch (IOException e){
            System.err.println("初始化终端失败：" + e.getMessage());
            return;
        }
        CancelToken cancelToken = new CancelToken();
        CardPrompter prompter = new CardPrompter(terminal);
        Approver approvel = new CliApprover(prompter, cancelToken);
        QuestionAsker asker = new CliQuestionAsker(prompter, cancelToken);    // 提问：模型主动澄清
        //3、工具调用
        ToolRegistry registry = new ToolRegistry();
        registry.register(new ReadTool());
        registry.register(new GlobTool());
        registry.register(new GrepTool());
        registry.register(new EditTool());
        registry.register(new WriteTool());
        registry.register(new BashTool());
        registry.register(new AskUserQuestionTool(asker));
        // 4、空钩子链
        HookChain hookChain = new HookChain(List.of(
                new ApprovalHook(approvel)
        ));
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
                modelClient,
                assembler,
                registry,
                hookChain,
                renderer,
                config,
                cancelToken
        );

        Repl  repl = new Repl(config, session,agentLoop,renderer, terminal, cancelToken);
        repl.start();
    }
}
