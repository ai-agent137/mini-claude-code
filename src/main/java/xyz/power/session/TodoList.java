package xyz.power.session;

import java.util.ArrayList;
import java.util.List;

public class TodoList {
    private final List<TodoItem> items = new ArrayList<>();

    /** 用新清单整体替换旧清单。 */
    public void replace(List<TodoItem> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
    }

    /** 当前清单（只读副本）。 */
    public List<TodoItem> items() {
        return List.copyOf(items);
    }

    /** 处于"进行中"的待办数量（用于校验"恰好一个进行中"）。 */
    public long inProgressCount() {
        return items.stream().filter(i -> i.status() == TodoItem.Status.IN_PROGRESS).count();
    }

    /** 是否为空。 */
    public boolean isEmpty() {
        return items.isEmpty();
    }

    /** 清空（会话清空时调用）。 */
    public void clear() {
        items.clear();
    }
}
