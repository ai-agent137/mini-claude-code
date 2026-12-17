package xyz.power.config;

/** 对应 mcc.yml 的配置对象。 */
public class MccConfig {
    public String apiKey;
    public String model;
    public String baseUrl;
    public int maxSteps() {
        return 40;
    }
}
