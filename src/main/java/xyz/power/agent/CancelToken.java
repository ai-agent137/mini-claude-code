package xyz.power.agent;

public class CancelToken {
    private volatile boolean cancelled = false;

    /** Repl 装的 Ctrl-C（SIGINT）处理函数在用户按下时调用，置位取消信号。 */
    public void cancel() {
        cancelled = true;
    }

    /** 各安全检查点查询是否已被取消。 */
    public boolean isCancelled() {
        return cancelled;
    }

    /** 每次新任务开始前复位：上一条输入的取消不应影响下一条。 */
    public void reset() {
        cancelled = false;
    }
}
