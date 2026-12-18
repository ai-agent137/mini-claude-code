package xyz.power.config;

/** 对应 mcc.yml 的配置对象。 */
public class MccConfig {
    public String apiKey;
    public String model;
    public String baseUrl;
    /** 默认启用沙箱。 */
    public static final boolean DEFAULT_SANDBOX = true;
    /** 默认 Bash 超时：2 分钟。 */
    public static final long DEFAULT_BASH_TIMEOUT_MS = 120_000;
    public int maxSteps() {
        return 40;
    }
}
