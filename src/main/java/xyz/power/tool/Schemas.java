package xyz.power.tool;

import org.springframework.ai.chat.messages.AssistantMessage;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 构造工具参数 JSON Schema。 */
public class Schemas {
    /** 构造一个 object 类型的参数 Schema。 */
    public static Map<String, Object> object(Map<String, Object> properties, List<String> required) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", required);
        return schema;
    }
    public static Map<String, Object> prop(String type, String description) {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("type", type);
        props.put("description", description);
        return props;
    }
    public static Map<String, Object> prop(String type, String description,  List<String> enumValues) {
        Map<String, Object> p = prop(type, description);
        p.put("enum", enumValues);
        return p;
    }

}
