package xyz.power.config;

/** 依次加载默认值、全局配置和项目级配置。 */
public class ConfigLoader {
    private MccConfig config = new MccConfig();
    public ConfigLoader() {
    }
    public MccConfig load() {
        return config;
    }

}
