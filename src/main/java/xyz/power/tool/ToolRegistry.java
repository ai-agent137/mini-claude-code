package xyz.power.tool;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** 工具注册表。 */
public class ToolRegistry {
    private final Map<String, Tool> tools = new LinkedHashMap<>();
    public void register(Tool tool) {tools.put(tool.name(), tool);}
    public Optional<Tool> find(String name) { return Optional.ofNullable(tools.get(name)); }
    public Collection<Tool> all() { return tools.values(); }
}
