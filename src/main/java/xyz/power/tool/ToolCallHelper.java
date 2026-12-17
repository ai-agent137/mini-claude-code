package xyz.power.tool;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.chat.messages.AssistantMessage;

import java.util.LinkedHashMap;
import java.util.Map;

/** 解析和构造工具调用参数。 */
public class ToolCallHelper {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    /** 读取整数参数，不存在或非法时返回默认值。 */
    public static Integer getInt(AssistantMessage.ToolCall call, String key, Integer defaultValue) {
        Object v = arguments(call).get(key);
        if (v == null) {
            return defaultValue;
        }
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
    /** 读取布尔参数，不存在时返回默认值。 */
    public static boolean getBool(AssistantMessage.ToolCall call, String key, boolean defaultValue) {
        Object v = arguments(call).get(key);
        if (v == null) {
            return defaultValue;
        }
        if (v instanceof Boolean b) {
            return b;
        }
        return Boolean.parseBoolean(String.valueOf(v).trim());
    }
    /**
     * 把 arguments JSON 解析成 Map。空白或非法 JSON 按空参数处理，不让一次坏参数打断循环。
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> arguments(AssistantMessage.ToolCall call) {
        if (call == null) {
            return Map.of();
        }
        String argumentsJson = call.arguments();
        if (argumentsJson == null || argumentsJson.isBlank()) {
            return Map.of();
        }
        try {
            return MAPPER.readValue(argumentsJson, Map.class);
        } catch (Exception e) {
            return Map.of();
        }
    }
    /** 读取字符串参数，不存在时返回默认值。 */
    public static String getString(AssistantMessage.ToolCall call, String key, String defaultValue) {
        Object v = arguments(call).get(key);
        return v == null ? defaultValue : String.valueOf(v);
    }
}
