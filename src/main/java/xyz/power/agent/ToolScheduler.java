package xyz.power.agent;

import org.springframework.ai.chat.messages.AssistantMessage;
import xyz.power.tool.Tool;
import xyz.power.tool.ToolContext;
import xyz.power.tool.ToolRegistry;
import xyz.power.tool.ToolResult;
import xyz.power.tool.hook.HookChain;
import xyz.power.tool.hook.PreExecuteHook;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class ToolScheduler {
    private final ToolRegistry registry;
    private final HookChain hookChain;
    private final ExecutorService pool;
    public ToolScheduler(ToolRegistry registry, HookChain hookChain) {
        this.registry = registry;
        this.hookChain = hookChain;
        this.pool = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "mcc-tool");
            t.setDaemon(true);
            return t;
        });
    }
    public List<ToolResult> execute(List<AssistantMessage.ToolCall> calls, ToolContext ctx) {
        ToolResult[] results = new ToolResult[calls.size()];
        int i = 0;
        while (i < calls.size()) {
            // 取消检查点：已取消则不再派发，剩余调用标记为"未执行"。
            if (isCancelled(ctx)) {
                break;
            }
            if (isConcurrencySafe(calls.get(i))) {
                // 攒一批连续的可并行调用，一起提交线程池。
                List<Future<?>> futures = new ArrayList<>();
                int j = i;
                while (j < calls.size() && isConcurrencySafe(calls.get(j))) {
                    final int idx = j;
                    futures.add(pool.submit(() -> results[idx] = runOne(calls.get(idx), ctx)));
                    j++;
                }
                awaitAll(futures);
                i = j;
            } else {
                // 串行执行一个有副作用的调用。
                results[i] = runOne(calls.get(i), ctx);
                i++;
            }
        }
        // 把因取消而未派发的尾部调用填成"已取消"，保证结果与 calls 一一对应。
        for (int k = 0; k < results.length; k++) {
            if (results[k] == null) {
                results[k] = ToolResult.cancelled();
            }
        }
        return List.of(results);
    }
    /** 等待一批并行任务全部完成。 */
    private static void awaitAll(List<Future<?>> futures) {
        for (Future<?> f : futures) {
            try {
                f.get();
            } catch (Exception e) {
                // 单个任务的异常已在 safeExecute 内转成错误结果，这里理论上不会抛；兜底忽略。
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }
    /** 执行单个工具调用：未知工具 / 钩子拒绝 / 正常执行，分别回填对应结果。 */
    private ToolResult runOne(AssistantMessage.ToolCall call, ToolContext ctx) {
        Tool tool = registry.find(call.name()).orElse(null);
        if (tool == null) {
            // 未知工具不中断循环，回填错误观察，让模型改用正确的工具。
            return ToolResult.error("未知工具：" + call.name());
        }
        // 执行前钩子（M1/M2 空链，全部放行；M3 的审批、M6 的 Plan Mode 挂在这里）。
        PreExecuteHook.Decision decision = hookChain.beforeExecute(call, tool, ctx);
        if (!decision.allowed()) {
            return ToolResult.denied(call, decision.reason()); // 带回拒绝原因回填给模型
        }
        return safeExecute(tool, call, ctx);
    }
    /** 执行工具并捕获异常，保证并行批里单个工具崩溃不影响其它工具与整个循环。 */
    private ToolResult safeExecute(Tool tool, AssistantMessage.ToolCall call, ToolContext ctx) {
        try {
            return tool.execute(call, ctx);
        } catch (Exception e) {
            return ToolResult.error("工具执行失败：" + e.getMessage());
        }
    }
    /** 该调用对应的工具是否可并行（未知工具按不可并行处理，走串行分支以便回填错误）。 */
    private boolean isConcurrencySafe(AssistantMessage.ToolCall call) {
        return registry.find(call.name()).map(Tool::isConcurrencySafe).orElse(false);
    }
    /** 当前上下文是否已被取消（cancelToken 可能为 null，兼容不带取消的调用方）。 */
    private static boolean isCancelled(ToolContext ctx) {
        return ctx.cancelToken() != null && ctx.cancelToken().isCancelled();
    }
}
