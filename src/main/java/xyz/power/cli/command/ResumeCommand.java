package xyz.power.cli.command;

import xyz.power.cli.Renderer;
import xyz.power.persistence.SessionLoader;
import xyz.power.persistence.SessionPaths;
import xyz.power.persistence.SessionStore;
import xyz.power.persistence.TodoSnapshotStore;
import xyz.power.session.Session;

import java.nio.file.Path;
import java.util.Optional;

public class ResumeCommand implements SlashCommand{
    private final Session session;
    private final SessionPaths paths;
    private final Renderer renderer;
    private final SessionLoader loader = new SessionLoader();
    public ResumeCommand(Session session, SessionPaths paths, Renderer renderer) {
        this.session = session;
        this.paths = paths;
        this.renderer = renderer;
    }

    @Override
    public String name() {
        return "resume";
    }

    @Override
    public String description() {
        return "恢复上次会话，接着上次的进度继续（/resume 或 /resume <sessionId>）";
    }

    @Override
    public boolean run(String args) {
        Path projectRoot = session.workingDir();
        Optional<String> sessionId = (args == null || args.isBlank())
                ? paths.latestSessionId(projectRoot)   // 不带参数：最近一次
                : Optional.of(args.strip());           // 指定 sessionId
        if (sessionId.isEmpty()) {
            renderer.info("没有可恢复的会话。");
            return false;
        }

        String id = sessionId.get();
        SessionStore store = new SessionStore(paths.sessionLog(projectRoot, id));
        TodoSnapshotStore todoStore = new TodoSnapshotStore(paths.todoSnapshot(projectRoot, id));

        SessionLoader.Result result = loader.restore(session, id, store, todoStore);
        if(result.messageCount() == 0) {
            renderer.info("没有可恢复的会话。");
            return false;
        }
        renderer.resumed(result.messageCount(), result.todos());
        return false;
    }
}
