package xyz.power.permission;

public record Approval(Kind kind, String reason) {
    public enum Kind{
        /** 允许：只放行当前这一次，下次同类仍会再问。 */
        ALLOW_ONCE,
        /** 允许本会话内的同类操作：本次放行并记入 PermissionState，之后同类不再询问。 */
        ALLOW_SESSION,
        /** 拒绝，并说明原因：不执行，把原因回填给模型让它换做法。 */
        REJECT
    }
    public static Approval allowOnce() {
        return new Approval(Kind.ALLOW_ONCE, null);
    }

    public static Approval allowSession() {
        return new Approval(Kind.ALLOW_SESSION, null);
    }

    public static Approval reject(String reason) {
        return new Approval(Kind.REJECT, reason);
    }
}
