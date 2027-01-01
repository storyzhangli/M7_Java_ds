package com.zl.d79.ops;

import com.zl.d79.logging.TraceIdFilter;
import org.slf4j.MDC;

import java.util.Map;

/**
 * 请求上下文跨线程传递（D79-R1 新增）。
 *
 * <p><b>解决什么问题</b>：{@code TraceIdFilter} 的 requestId 落在 MDC（ThreadLocal 语义），
 * 业务链一旦进入虚拟线程/Reactor 回调/自建执行器，MDC 即断链——观测面上"一次请求"
 * 会碎裂成多条无主日志。本类提供 capture/runWith 快照恢复原语：在请求线程 capture，
 * 在任意工作线程 runWith 恢复，结束后还原，不污染池化线程。</p>
 *
 * <p><b>与既有面的关系</b>：{@code ModelCallRecorder.start(traceId, ...)} 已示范
 * "请求线程预捕获 → 异步生命周期携带"的做法（其 Call 持有 traceId 字段）；本类把该
 * 做法泛化为通用原语，供工具执行、Workflow 步骤、降级臂等异步挂点复用。</p>
 *
 * <p><b>如实边界（R2 整改③更新）</b>：MCP-over-HTTP 形态的业务 TraceId 已经由请求头
 * 入站（服务端 TraceIdFilter 复用）+ transportContext 桥接（{@code McpAuthContextBridge}），
 * handler 线程用本类恢复即与业务请求同 TraceId；<b>stdio 独立进程</b>形态协议帧不携带
 * 本系统 requestId，该段仍按 ObservTraceAxis.BRIDGE 桥接轴如实申报，绝不伪造。</p>
 *
 * @author 项目迭代（D79-R1：日志、指标、Trace 与 Token 统计）
 */
public final class RequestTraceContext {

    private RequestTraceContext() {
    }

    /** 当前线程 MDC 快照（可为 null——无请求上下文时如实返回 null，不合成假 ID）。 */
    public static Map<String, String> capture() {
        return MDC.getCopyOfContextMap();
    }

    /**
     * 在给定快照下执行并完整还原调用线程 MDC。
     *
     * @param snapshot {@link #capture()} 产物；null = 执行前清空 MDC（防池化线程残留上一请求）
     */
    public static void runWith(Map<String, String> snapshot, Runnable body) {
        Map<String, String> previous = MDC.getCopyOfContextMap();
        try {
            if (snapshot != null) {
                MDC.setContextMap(snapshot);
            } else {
                MDC.clear();
            }
            body.run();
        } finally {
            if (previous != null) {
                MDC.setContextMap(previous);
            } else {
                MDC.clear();
            }
        }
    }

    /**
     * 带返回值的快照执行（R2 整改③新增；语义与 {@link #runWith} 完全一致，
     * 供 handler 这类必须回传结果的收口点复用，不复制逻辑）。
     */
    public static <T> T callWith(Map<String, String> snapshot, java.util.function.Supplier<T> body) {
        java.util.concurrent.atomic.AtomicReference<T> out = new java.util.concurrent.atomic.AtomicReference<>();
        runWith(snapshot, () -> out.set(body.get()));
        return out.get();
    }

    /** 包装为可提交执行器的任务（提交线程此刻的 MDC 随任务迁移）。 */
    public static Runnable wrap(Runnable body) {
        Map<String, String> snapshot = capture();
        return () -> runWith(snapshot, body);
    }

    /** 当前线程的 requestId（与日志 MDC 键同源；无上下文返回 null，由调用方如实记 UNTRACKED）。 */
    public static String currentRequestId() {
        return TraceIdFilter.currentTraceId();
    }
}
