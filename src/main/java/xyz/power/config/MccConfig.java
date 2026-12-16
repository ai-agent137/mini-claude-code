package xyz.power.config;

/** 对应 mcc.yml 的配置对象。 */
public class MccConfig {
    private final int maxSteps = 20;
    public int maxSteps() {
        return maxSteps;
    }
}
