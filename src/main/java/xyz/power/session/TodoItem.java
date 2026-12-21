package xyz.power.session;

public record TodoItem(String content, String activeForm, Status status) {
    /** 待办状态。 */
    public enum Status {
        PENDING, IN_PROGRESS, COMPLETED;

        /** 从字符串解析（大小写不敏感，兼容 in_progress / in-progress）。 */
        public static Status from(String s) {
            if (s == null) {
                return PENDING;
            }
            String v = s.trim().toUpperCase().replace('-', '_');
            return switch (v) {
                case "IN_PROGRESS" -> IN_PROGRESS;
                case "COMPLETED" -> COMPLETED;
                default -> PENDING;
            };
        }
    }
}
