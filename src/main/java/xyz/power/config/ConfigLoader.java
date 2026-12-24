package xyz.power.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** 从工作目录的 .env 读取配置，系统环境变量优先。 */
public class ConfigLoader {
    private static final Pattern ENTRY = Pattern.compile(
            "^(?:export\\s+)?(OPENAI_API_KEY|OPENAI_MODEL|OPENAI_BASE_URL)\\s*=\\s*(.*)$");
    /** 可变的配置累加器，字段初始化为内置默认值。 */
    private static final class Settings {
        String apiKey;
        String model;
        String baseUrl;
        boolean sandbox = MccConfig.DEFAULT_SANDBOX;
        long bashTimeoutMs = MccConfig.DEFAULT_BASH_TIMEOUT_MS;
        String stateDir = MccConfig.DEFAULT_STATE_DIR;
        public Settings() {
            Map<String, String> file = readEnv(Path.of(".env"));

            apiKey = file.getOrDefault("OPENAI_API_KEY", System.getenv("OPENAI_API_KEY"));
            model = file.getOrDefault("OPENAI_MODEL", System.getenv("OPENAI_MODEL"));
            baseUrl = file.getOrDefault("OPENAI_BASE_URL", System.getenv("OPENAI_BASE_URL"));
            if (apiKey == null || apiKey.isBlank()) {
                System.err.println("缺少 OPENAI_API_KEY，请在 .env 或系统环境变量中设置 API 密钥。");
                System.exit(1);
            }
            if (model == null || model.isBlank()) {
                System.err.println("缺少 OPENAI_MODEL，请在 .env 或系统环境变量中设置模型名称。");
                System.exit(1);
            }
        }

        private Map<String, String> readEnv(Path path) {
            Map<String, String> values = new HashMap<>();
            try {
                for (String line : Files.readAllLines(path)) {
                    var entry = ENTRY.matcher(line.strip());
                    if (!entry.matches()) continue;
                    String value = entry.group(2);
                    if (value.startsWith("\"") || value.startsWith("'")) {
                        int end = value.indexOf(value.charAt(0), 1);
                        if (end < 0) {
                            throw new IllegalArgumentException(".env 中 " + entry.group(1) + " 的引号未闭合");
                        }
                        value = value.substring(1, end);
                    } else {
                        value = value.replaceFirst("(?:^|\\s+)#.*$", "");
                    }
                    values.put(entry.group(1), value);
                }
            } catch (NoSuchFileException ignored) {
                // 允许仅使用系统环境变量。
            } catch (IOException e) {
                throw new UncheckedIOException("无法读取 " + path.toAbsolutePath(), e);
            }
            return values;
        }
    }
    public MccConfig load() {
        Settings s = new Settings();

        return new MccConfig(
                s.apiKey, s.model, s.baseUrl, s.sandbox,s.bashTimeoutMs, s.stateDir);
    }


}
