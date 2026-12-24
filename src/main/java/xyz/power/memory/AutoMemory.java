package xyz.power.memory;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

public class AutoMemory {
    public static final String INDEX_NAME = MemoryPromptText.ENTRYPOINT_NAME;

    /** 索引行数上限。 */
    static final int MAX_INDEX_LINES = 200;
    /** 索引字节数上限。 */
    static final int MAX_INDEX_BYTES = 25_000;  private final Path memoryDir;

    public AutoMemory(Path memoryDir) {
        this.memoryDir = memoryDir;
    }
    public Path dir() {
        return memoryDir;
    }
    public void ensureMemoryDirExists() {
        try {
            Files.createDirectories(memoryDir);
        }catch (IOException e) {
            System.err.println("创建记忆目录失败（已忽略，模型写入时会再尝试）：" + e.getMessage());
        }
    }
    public Optional<String> readMemoryIndex() {
        Path index = memoryDir.resolve(INDEX_NAME);
        if(!Files.isRegularFile(index)) {
            return Optional.empty();
        }
        try(BufferedReader reader = Files.newBufferedReader(index, StandardCharsets.UTF_8)){
            StringBuilder body = new StringBuilder();
            int lines = 0;
            int bytes = 0;
            String exceeded = null;
            String line;

            while((line = reader.readLine()) != null) {
                if(body.isEmpty() && line.isBlank()) {
                    continue;
                }
                int extra = line.getBytes(StandardCharsets.UTF_8).length + (body.isEmpty() ? 0 : 1);
                if(lines >=MAX_INDEX_LINES || bytes + extra > MAX_INDEX_BYTES) {
                    exceeded = limitReason(lines >= MAX_INDEX_LINES, bytes + extra > MAX_INDEX_BYTES);
                    break;
                }
                if(!body.isEmpty()) {
                    body.append("\n");
                }
                body.append(line);
                lines++;
                bytes += extra;

            }
            String text = body.toString().strip();
            if (text.isEmpty() && exceeded == null) {
                return Optional.empty();
            }
            if(exceeded == null) {
                return Optional.of(text);
            }
            String warning = "> WARNING: " + INDEX_NAME + " 已超过" + exceeded
                    + "，只加载了其中一部分。请把索引保持成一行一条（~150 字符内），把正文移进主题文件。";
            return Optional.of(text.isEmpty() ? warning : text + "\n\n" + warning);

        }catch (IOException e) {
            return Optional.empty();
        }

    }
    /** 超限告警里说明撞上的是行数、字节，还是两者一起。 */
    private static String limitReason(boolean overLines, boolean overBytes) {
        if (overLines && overBytes) {
            return "行数（上限 " + MAX_INDEX_LINES + "）和字节（上限 " + MAX_INDEX_BYTES + "）";
        }
        if (overLines) {
            return "行数（上限 " + MAX_INDEX_LINES + "）";
        }
        return "字节（上限 " + MAX_INDEX_BYTES + "）——索引行写得太长";
    }
}
