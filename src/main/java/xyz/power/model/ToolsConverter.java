package xyz.power.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.jetbrains.annotations.NotNull;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import xyz.power.tool.Tool;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/** 把项目的 Tool 转成只含定义的 ToolCallback。 */
public class ToolsConverter {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    public static  List<ToolCallback> toToolCallbacks(Collection<Tool> tools) {
        List<ToolCallback> callbacks = new ArrayList<>();
        for (Tool tool : tools) {
            ToolDefinition def = ToolDefinition.builder()
                    .name(tool.name())
                    .description(tool.description())
                    .inputSchema(toJsonString(tool.paramsSchema()))
                    .build();
            callbacks.add(new ToolCallback() {
                @NotNull
                @Override
                public ToolDefinition getToolDefinition() {
                    return def;
                }

                @NotNull
                @Override
                public String call(@NotNull String toolInput) {
                    throw new UnsupportedOperationException(
                            "工具 " + def.name() + " 由 mini Claude Code 自己的控制循环执行，不应由框架直接调用。");
                }
            });
        }
        return callbacks;
    }
    private static String toJsonString( Map<String, Object> schema) {
        try{
            return MAPPER.writeValueAsString(schema);
        }catch (Exception e){
            // Schema 由我们自己构造，正常不会失败；兜底返回一个空对象 Schema。
            return "{\"type\":\"object\",\"properties\":{}}";
        }
    }
}
