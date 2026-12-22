package xyz.power.tool.builtin;

import org.springframework.ai.chat.messages.AssistantMessage;
import xyz.power.tool.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** 读取文件。 */
public class ReadTool implements Tool {
    /** 默认最多读取的行数。 */
    private static final int DEFAULT_LIMIT = 2000;

    /** 文件大小上限（字节），超过则拒绝，避免一次性读入超大文件。 */
    private static final long MAX_SIZE_BYTES = 10L * 1024 * 1024;
    /** 常见二进制文件扩展名，按扩展名快速拒绝。 */
    private static final Set<String> BINARY_EXTENSIONS = Set.of(
            "class", "jar", "war", "zip", "tar", "gz", "7z", "rar",
            "exe", "dll", "so", "dylib", "o", "a", "bin",
            "png", "jpg", "jpeg", "gif", "webp", "bmp", "ico", "pdf",
            "mp3", "mp4", "mov", "avi", "woff", "woff2", "ttf", "otf", "eot"
    );
    @Override
    public String name() {
        return "Read";
    }

    @Override
    public String description() {
        return """
                读取本地文件系统中的一个文件。
                用法：
                - file_path 必须是绝对路径，不能是相对路径。
                - 默认从文件开头读取，最多 2000 行；文件很大时用 offset 和 limit 读取指定部分。
                - 返回内容采用 cat -n 格式，带从 1 开始的行号。
                - 只能读取文件，不能读取目录。
                - 读取不存在的文件会返回错误（可据此改用 Glob 查找正确路径）。""";
    }

    @Override
    public Map<String, Object> paramsSchema() {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("file_path", Schemas.prop("string", "要读取文件的绝对路径"));
        props.put("offset", Schemas.prop("integer", "起始行号（从 1 开始，可选；仅在文件很大需要分段读时提供）"));
        props.put("limit", Schemas.prop("integer", "读取的行数（可选；仅在需要分段读时提供）"));
        return Schemas.object(props, List.of("file_path"));
    }

    @Override
    public boolean isReadOnly() {
        return true;
    }

    @Override
    public boolean isConcurrencySafe() {
        return true;
    }

    @Override
    public int maxResultChars() {
        return -1;
    }
    /** 取小写扩展名（不含点），没有扩展名则返回空串。 */
    private static String extensionOf(Path path) {
        String fileName = path.getFileName().toString();
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase();
    }
    @Override
    public ToolResult execute(AssistantMessage.ToolCall call, ToolContext context) {
        String filePath = ToolCallHelper.getString(call, "file_path", "").strip();
        if(filePath.isEmpty()) {
            return ToolResult.error("缺少必填参数 file_path。");
        }
        Path path = Path.of(filePath);
        // 要求绝对路径（避免相对路径带来的歧义）。
        if (!path.isAbsolute()) {
            return ToolResult.error("file_path 必须是绝对路径，收到的是相对路径：" + filePath);
        }
        if (!Files.exists(path)) {
            return ToolResult.error("文件不存在：" + filePath + "。可用 Glob 按文件名模式查找正确路径。");
        }
        if (Files.isDirectory(path)) {
            return ToolResult.error("这是一个目录，不是文件：" + filePath + "。可用 Glob 或 Grep 查看目录内容。");
        }
        // 按扩展名拒绝二进制文件。
        String ext = extensionOf(path);
        if (BINARY_EXTENSIONS.contains(ext)) {
            return ToolResult.error("无法读取二进制文件（." + ext + "）：" + filePath);
        }
        try{
            long size = Files.size(path);
            if (size > MAX_SIZE_BYTES) {
                return ToolResult.error("文件过大（" + size + " 字节），超过上限。请用 offset 和 limit 分段读取，或改用 Grep 检索。");
            }
            byte[] bytes = Files.readAllBytes(path);
            if(looksBinary(bytes)) {
                return ToolResult.error("无法读取二进制文件：" + filePath);
            }
            String text = new String(bytes, StandardCharsets.UTF_8);
            List<String> lines = splitLines(text);
            int totalLines = lines.size();
            // 登记"本会话读过此文件"，供 Edit/Write 的"改前先读"校验（M2）。
            context.workspace().markRead(path);
            if (totalLines == 0) {
                return ToolResult.ok("<系统提醒：文件存在但内容为空。>");
            }
            int offset = Math.max(1, ToolCallHelper.getInt(call, "offset", 1));
            int limit = ToolCallHelper.getInt(call, "limit", DEFAULT_LIMIT);
            int from = offset -1;
            int to = Math.min(lines.size(), from + limit);
            StringBuilder sb = new StringBuilder();
            for (int i =from; i < to; i++) {
                sb.append(String.format("%6d\t%s%n", i + 1, lines.get(i)));
            }
            return ToolResult.ok(sb.toString());

        }catch (IOException e){
            return ToolResult.error("读取文件失败：" + e.getMessage());
        }
    }
    /** 粗略判断是否为二进制：前若干字节里出现 NUL。 */
    private static boolean looksBinary(byte[] bytes) {
        int scan = Math.min(bytes.length, 8000);
        for (int i = 0; i < scan; i++) {
            if (bytes[i] == 0) {
                return true;
            }
        }
        return false;
    }
    /** 按行拆分，兼容 \n 与 \r\n，保留中间空行。 */
    private static List<String> splitLines(String text) {
        // -1 保留末尾空串之外的结构；这里用 split 后手动处理末尾换行。
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n');
        if (normalized.isEmpty()) {
            return List.of();
        }
        String[] arr = normalized.split("\n", -1);
        // 若文件以换行结尾，split 会多出一个末尾空串，去掉它以免多显示一行。
        List<String> list = new ArrayList<>(List.of(arr));
        if (!list.isEmpty() && list.get(list.size() - 1).isEmpty() && normalized.endsWith("\n")) {
            list.remove(list.size() - 1);
        }
        return list;
    }
}
