package xyz.power.config;

/** 对应 mcc.yml 的配置对象。 */
public record MccConfig (
         String apiKey,
         String model,
         String baseUrl,
         boolean sandbox,
         long bashTimeoutMs,
         String stateDir
) {

    /** 默认启用沙箱。 */
    public static final boolean DEFAULT_SANDBOX = true;
    /** 默认 Bash 超时：2 分钟。 */
    public static final long DEFAULT_BASH_TIMEOUT_MS = 120_000;
    /** 默认状态根目录（M4）：~/.mcc。 */
    public static final String DEFAULT_STATE_DIR = "~/.mcc";
    public int maxSteps() {
        return 40;
    }
}
