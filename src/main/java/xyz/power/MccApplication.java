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
import xyz.power.memory.AgentMemory;
import xyz.power.memory.AutoMemory;
import xyz.power.memory.MemoryStage;
import xyz.power.model.ModelClient;
import xyz.power.permission.ApprovalHook;
import xyz.power.permission.Approver;
import xyz.power.persistence.SessionPaths;
import xyz.power.persistence.SessionStore;
import xyz.power.persistence.TodoSnapshotStore;
import xyz.power.session.Session;
import xyz.power.tool.ToolRegistry;
import xyz.power.tool.builtin.*;
import xyz.power.tool.hook.HookChain;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

/** 程序入口，装配各组件并启动 REPL 会话。 */
public class MccApplication {
    public static void main(String[] args) {
        // 1) 确定工作目录：参数优先，否则取进程当前目录。
        Path workingDir = (args.length > 0 ? Path.of(args[0]) : Path.of(System.getProperty("user.dir")))
                .toAbsolutePath().normalize();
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
        registry.register(new TodoWriteTool());
        // 长期记忆
        Path stateDir = resolveStateDir(config.stateDir());
        SessionPaths paths = new SessionPaths(stateDir);
        Path memoryDir = paths.memoryDir(workingDir);
        AgentMemory agentMemory = new AgentMemory(workingDir, stateDir);
        AutoMemory autoMemory = new AutoMemory(memoryDir);
        autoMemory.ensureMemoryDirExists();

        // 4、钩子链
        HookChain hookChain = new HookChain(List.of(
                new ApprovalHook(approvel)
        ));
        // 5、上下文组装
        ContextAssembler assembler = new ContextAssembler(List.of(
                new SystemPromptStage(SystemPrompt.TEXT),
                new MemoryStage(agentMemory,autoMemory),
                new HistoryStage()
        ));
        // 6、回话状态
        Session session = new Session(workingDir);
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

        // M4 持久化
        String sessionId = UUID.randomUUID().toString();
        SessionStore store = new SessionStore(paths.sessionLog(workingDir,sessionId));
        TodoSnapshotStore todoStore = new TodoSnapshotStore(paths.todoSnapshot(workingDir, sessionId));
        session.attachPersistence(sessionId, store, todoStore);

        Repl  repl = new Repl(config, session,agentLoop,renderer, terminal, cancelToken,
                stateDir,paths
        );
        repl.start();
    }
    /** 把配置里的 stateDir 解析成绝对路径：展开前导 {@code ~} 为用户主目录（默认 ~/.mcc）。 */
    private static Path resolveStateDir(String stateDir) {
        String value = (stateDir == null || stateDir.isBlank())? MccConfig.DEFAULT_STATE_DIR : stateDir.trim();
        String home = System.getProperty("user.home");
        if (value.equals("~")) {
            value = home;
        } else if (value.startsWith("~/")) {
            value = home + value.substring(1);
        }
        return Path.of(value).toAbsolutePath().normalize();
    }
}
