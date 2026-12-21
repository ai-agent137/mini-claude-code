package xyz.power.tool.base;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public class Sandbox {
    private static final AtomicBoolean WARNED = new AtomicBoolean();
    public Sandbox() {

    }
    public static List<String> wrap(String command, Path projectDir) {
        String os = System.getProperty("os.name", "").toLowerCase();
        if (isWindows(os)) {
            // Windows 没有 sandbox-exec / bwrap，也没有 `which`：直接降级，不做探测。
            warnOnce();
            return List.of( "wsb", "exec","-c", "cmd.exe", "/c", command);
//            return shellArgv(command, true);
        }
        if (os.contains("mac") && hasExecutable("sandbox-exec")) {
            return List.of("sandbox-exec", "-p", seatbeltProfile(projectDir), "/bin/sh", "-c", command);
        }
        if (os.contains("linux") && hasExecutable("bwrap")) {
            return bubblewrapArgv(command, projectDir);
        }
        warnOnce();
        return shellArgv(command, false);
    }
    /** 不加沙箱时的直接执行形式。 */
    public static List<String> plain(String command) {
        return shellArgv(command, isWindows(System.getProperty("os.name", "").toLowerCase()));
    }
    /**
     * 解释一条 shell 命令的 argv：Windows 用 {@code cmd.exe /c}，其余平台用 {@code /bin/sh -c}。
     * Windows 上不存在 {@code /bin/sh}，写死会导致所有命令都"启动失败"。
     */
    static List<String> shellArgv(String command, boolean windows) {
        return windows
                ? List.of("cmd.exe", "/c", command)
                : List.of("/bin/sh", "-c", command);
    }
    /** 是否 Windows。用 startsWith 而不是 contains("win")：因为 "darwin" 里也含 "win"。 */
    static boolean isWindows(String lowerCaseOsName) {
        return lowerCaseOsName.startsWith("windows");
    }
    /** macOS seatbelt profile：默认允许，禁止一切写，再放开项目目录与临时目录的写。 */
    private static String seatbeltProfile(Path projectDir) {
        String dir = projectDir.toAbsolutePath().normalize().toString();
        return "(version 1)\n"
                + "(allow default)\n"
                + "(deny file-write*)\n"
                + "(allow file-write* (subpath \"" + dir + "\")"
                + " (subpath \"/tmp\") (subpath \"/private/tmp\") (subpath \"/dev\"))\n";
    }
    /** Linux bubblewrap：根只读、项目目录可写、保留 /dev /proc /tmp。 */
    private static List<String> bubblewrapArgv(String command, Path projectDir) {
        String dir = projectDir.toAbsolutePath().normalize().toString();
        return List.of(
                "bwrap",
                "--ro-bind", "/", "/",
                "--dev", "/dev",
                "--proc", "/proc",
                "--tmpfs", "/tmp",
                "--bind", dir, dir,
                "/bin/sh", "-c", command
        );
    }

    /** 检测某个可执行文件是否可用（执行 `which`）。 */
    private static boolean hasExecutable(String name) {
        try {
            Process p = new ProcessBuilder("which", name).redirectErrorStream(true).start();
            boolean done = p.waitFor(3, TimeUnit.SECONDS);
            if (!done) {
                p.destroyForcibly();
                return false;
            }
            return p.exitValue() == 0;
        } catch (Exception e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            return false;
        }
    }
    private static void warnOnce() {
        if (WARNED.compareAndSet(false, true)) {
            System.err.println("⚠ 未检测到可用沙箱（sandbox-exec / bwrap），Bash 命令将不受沙箱限制地执行。");
        }
    }
}
