package xyz.power.cli;

import org.jline.reader.EndOfFileException;
import org.jline.reader.LineReader;
import org.jline.reader.LineReaderBuilder;
import org.jline.reader.UserInterruptException;
import org.jline.terminal.Terminal;

import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;

public class CardPrompter {
    private static final boolean COLOR = System.getenv("NO_COLOR") == null;
    private static final String RESET = "\u001B[0m";
    private static final String BOLD = "\u001B[1m";
    private static final String DIM = "\u001B[2m";

    private final Terminal terminal;
    private final LineReader reader;
    public CardPrompter(Terminal terminal) {
        this.terminal = terminal;
        this.reader = LineReaderBuilder.builder().terminal(terminal).build();
    }
    /**
     * 单选。返回选中项的下标（从 0 起）；用户取消时返回 -1。
     *
     * @param preview 预览行（diff 摘要、将执行的命令、问题文本），可为 null
     * @param title   卡片标题
     * @param options 选项文案，按 1、2、3… 显示
     */
    public int select(List<String> preview, String title, List<String> options) {
        printCard(preview, title, options);
        String prompt = "  请选择 [1-" + options.size() + "]：";
        while (true) {
            String line = readLine(prompt);
            if (line == null) {
                return -1;
            }
            Integer index = parseSingle(line, options.size());
            if (index != null) {
                return index;
            }
            say("  请输入 1 到 " + options.size() + " 之间的编号。");
        }

    }
    /**
     * 多选。返回选中项的下标（按输入顺序、去重）；用户取消时返回 null。
     * 一行里用逗号、空格或中文逗号分隔，例如 {@code 1,3}。
     */
    public List<Integer> multiSelect(List<String> preview, String title, List<String> options) {
        printCard(preview, title, options);
        String prompt = "  请选择（多选用逗号分隔，如 1,3）：";
        while (true) {
            String line = readLine(prompt);
            if (line == null) {
                return null;
            }
            List<Integer> indexes = parseMulti(line, options.size());
            if (indexes != null) {
                return indexes;
            }
            say("  请输入有效编号，多选用逗号或空格分隔。");
        }
    }
    /**
     * 解析多选。合法时返回下标列表；有任何一个编号不合法，或一个都没选，返回 null（让上层再问一次）。
     */
    static List<Integer> parseMulti(String line, int optionCount) {
        if (line == null) {
            return null;
        }
        String text = line.strip();
        if (text.isEmpty()) {
            return null;
        }
        List<Integer> indexes = new ArrayList<>();
        for (String part : text.split("[,，、\\s]+")) {
            if (part.isEmpty()) {
                continue;
            }
            Integer one = parseSingle(part, optionCount);
            if (one == null) {
                return null;
            }
            if (!indexes.contains(one)) {
                indexes.add(one);
            }
        }
        return indexes.isEmpty() ? null : indexes;
    }
    private void say(String message) {
        PrintWriter w = terminal.writer();
        w.println(message);
        w.flush();
    }
    /** 解析单选编号，合法时返回从 0 起的下标，否则返回 null。 */
    static Integer parseSingle(String line, int optionCount) {
        if (line == null || optionCount <= 0) {
            return null;
        }
        String text = line.strip();
        if (!text.matches("\\d+")) {
            return null;
        }
        int n;
        try {
            n = Integer.parseInt(text);
        } catch (NumberFormatException e) {
            return null;
        }
        if (n < 1 || n > optionCount) {
            return null;
        }
        return n - 1;
    }
    /**
     * 读一行自由文本（拒绝原因、"其他"的补充说明）。
     * 用户按 Ctrl-C / Ctrl-D 时返回 null，调用方按取消任务处理。
     */
    public String readLine(String prompt) {
        try {
            return reader.readLine(prompt);
        } catch (UserInterruptException | EndOfFileException e) {
            return null;
        }
    }
    private void printCard(List<String> preview, String title, List<String> options) {
        PrintWriter w = terminal.writer();
        w.println();
        if (preview != null) {
            for (String line : preview) {
                w.println(dim("  " + line));
            }
        }
        if (title != null && !title.isBlank()) {
            w.println("  " + bold(title));
        }
        for (int i = 0; i < options.size(); i++) {
            w.println("    " + (i + 1) + ". " + options.get(i));
        }
        w.flush();
    }
    private static String bold(String s) {
        return COLOR ? BOLD + s + RESET : s;
    }

    private static String dim(String s) {
        return COLOR ? DIM + s + RESET : s;
    }
}
