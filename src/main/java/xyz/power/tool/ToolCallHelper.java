package xyz.power.tool;

import org.springframework.ai.chat.messages.AssistantMessage;

import java.util.LinkedHashMap;
import java.util.Map;

/** 解析和构造工具调用参数。 */
public class ToolCallHelper {
    public static Map<String, Object> arguments(AssistantMessage.ToolCall call) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", call.id());
        map.put("type", call.type());
        map.put("name", call.name());
        map.put("arguments", call.arguments());
        return map;
    }
}
