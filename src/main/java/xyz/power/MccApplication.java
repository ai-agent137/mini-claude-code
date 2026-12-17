package xyz.power;

import xyz.power.config.ConfigLoader;
import xyz.power.config.MccConfig;
import xyz.power.context.ContextAssembler;
import xyz.power.context.HistoryStage;
import xyz.power.context.SystemPrompt;
import xyz.power.context.SystemPromptStage;
import xyz.power.model.ModelClient;

import java.util.List;

/** 程序入口，装配各组件并启动 REPL 会话。 */
public class MccApplication {
    public static void main(String[] args) {
        // 1、加载配置
        MccConfig config = new ConfigLoader().load();
        ModelClient modelClient = new ModelClient(config);


        ContextAssembler assembler = new ContextAssembler(List.of(
                new SystemPromptStage(SystemPrompt.TEXT),
                new HistoryStage()
        ));
    }
}
