package xyz.power.memory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

public class AgentMemory {
    /** 约定文件名。 */
    public static final String AGENT_FILE = "AGENT.md";

    /** 项目级 {@code .mcc} 目录名：项目约定、配置、skills 都挂在这里（随仓库走）。 */
    public static final String PROJECT_DIR = ".mcc";
    private final Path projectRoot;   // 项目根，项目级 AGENT.md 落在其 .mcc/ 下
    private final Path stateDir;      // ~/.mcc，用于定位可选的全局 AGENT.md

    public AgentMemory(Path projectRoot, Path stateDir) {
        this.projectRoot = projectRoot;
        this.stateDir = stateDir;
    }
    public Optional<String> load() {
        StringBuilder sb = new StringBuilder();
        readIfExists(stateDir.resolve(AGENT_FILE))
                .ifPresent(text -> sb.append(text).append("\n\n"));
        readIfExists(projectRoot.resolve(PROJECT_DIR).resolve(AGENT_FILE))  // 项目级约定（<项目>/.mcc/AGENT.md，主路径）
                .ifPresent(sb::append);
        String merged = sb.toString().strip();
        return merged.isEmpty() ? Optional.empty() : Optional.of(merged);
    }

    private static Optional<String> readIfExists(Path path) {
        if (path == null  || !Files.isRegularFile(path)) {
            return Optional.empty();
        }
        try{
            String text = Files.readString(path, StandardCharsets.UTF_8);
            return text.isEmpty() ? Optional.empty(): Optional.of(text);
        } catch (IOException e) {
            return Optional.empty();
        }
    }
}
