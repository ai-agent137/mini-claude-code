package xyz.power.persistence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.Stream;

public class SessionPaths {
    private static final String LOG_SUFFIX = ".jsonl";
    private static final String TODO_SUFFIX = ".todos.json";
    private final Path stateDir;
    public SessionPaths(Path stateDir) {
        this.stateDir = stateDir;
    }
    public Path projectDir(Path projectDir) {
        String safe = sanitize(projectDir.toAbsolutePath().normalize().toAbsolutePath().toString());
        return stateDir.resolve("projects").resolve(safe);
    }
    /** 某次会话的待办快照文件：{@code <projectDir>/<sessionId>.todos.json}。 */
    public Path todoSnapshot(Path projectRoot, String sessionId) {
        return projectDir(projectRoot).resolve(sessionId + TODO_SUFFIX);
    }
    public Path memoryDir(Path projectRoot) {
        return projectDir(projectRoot).resolve("memory");
    }
    /** 某次会话的日志文件：{@code <projectDir>/<sessionId>.jsonl}。 */
    public Path sessionLog(Path projectRoot, String sessionId) {
        return projectDir(projectRoot).resolve(sessionId + LOG_SUFFIX);
    }
    public Optional<String> latestSessionId(Path projectRoot) {
        Path dir = projectDir(projectRoot);
        if(!Files.isDirectory(dir)) {
            return Optional.empty();
        }
        try(Stream<Path> files = Files.list(dir)){
            return files
                    .filter(p ->p.getFileName().toString().endsWith(LOG_SUFFIX))
                    .max(Comparator.comparingLong(p -> p.toFile().lastModified()))
                    .map(p -> {
                        String name = p.getFileName().toString();
                        return name.substring(0, name.length() -LOG_SUFFIX.length());
                    });
        } catch (IOException e) {
            return Optional.empty();
        }
    }
    public static String sanitize(String name) {
        return name.replaceAll("[^a-zA-Z0-9]", "-");
    }

}
