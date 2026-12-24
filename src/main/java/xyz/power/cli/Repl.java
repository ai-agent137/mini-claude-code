package xyz.power.cli;


import org.jline.reader.EndOfFileException;
import org.jline.reader.LineReader;
import org.jline.reader.LineReaderBuilder;
import org.jline.reader.UserInterruptException;
import org.jline.terminal.Terminal;
import xyz.power.agent.AgentLoop;
import xyz.power.agent.CancelToken;
import xyz.power.cli.command.ResumeCommand;
import xyz.power.cli.command.SlashCommand;
import xyz.power.config.MccConfig;
import xyz.power.persistence.SessionPaths;
import xyz.power.session.Session;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;


/** 交互式会话主循环，读取输入、分发斜杠命令并渲染输出。 */
public class Repl {
    private final MccConfig config;
    private final AgentLoop agentLoop;
    private final Renderer renderer;
    private final Session session;
    private final Terminal terminal;
    private final CancelToken cancelToken;
    private final Path stateDir;
    private final SessionPaths paths;
    // 斜杠命令
    private final Map<String, SlashCommand> commands = new LinkedHashMap<>();

    public Repl(
            MccConfig config,
            Session session,
            AgentLoop agentLoop,
            Renderer renderer,
            Terminal terminal,
            CancelToken cancelToken,
            Path stateDir,
            SessionPaths paths
    ) {
        this.config = config;
        this.session = session;
        this.agentLoop = agentLoop;
        this.renderer = renderer;
        this.terminal = terminal;
        this.cancelToken = cancelToken;
        this.stateDir = stateDir;
        this.paths = paths;
        registerCommands();
    }
    public void start() {
        LineReader reader = LineReaderBuilder.builder().terminal(terminal).build();
        while (true) {
            String line;
            try{
                line = reader.readLine("> ");

            }catch (UserInterruptException | EndOfFileException e) {// Ctrl-C / Ctrl-D：结束会话
                break;
            }
            if(line == null) break;
            if(line.isEmpty()) continue;
            if(line.startsWith("/")) {
                boolean exit = dispatchSlash(line);
                if(exit) break;
            }else {
                session.appendUserMessage(line);
                runTask();
            }
        }
    }
    private void runTask() {
        cancelToken.reset();
        Terminal.SignalHandler previous = terminal.handle(Terminal.Signal.INT, s -> cancelToken.cancel());
        try{
            agentLoop.run(session);
        }finally {
            terminal.handle(Terminal.Signal.INT, previous);

        }
    }
    /** 分发斜杠命令；返回 true 表示要退出。 */
    private boolean dispatchSlash(String line) {
        String body = line.substring(1); // 去掉前导 /
        int space = body.indexOf(' ');
        String name = space < 0 ? body : body.substring(0, space);
        String args = space < 0 ? "" : body.substring(space + 1).strip();

        SlashCommand command = commands.get(name);
        if (command == null) {
            renderer.info("未知命令：/" + name + "，输入 /help 查看可用命令。");
            return false;
        }
        return command.run(args);
    }
    /** 注册斜杠命令，顺序即 {@code /help} 的展示顺序。 */
    private void registerCommands() {
        add(new ResumeCommand(session, paths, renderer));
    }
    private void add(SlashCommand command) {
        commands.put(command.name(), command);
    }
}
