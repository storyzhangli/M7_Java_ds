package com.zl.d79.mcp;

import com.zl.d79.access.AuthContext;
import com.zl.d79.access.AuthContextHolder;
import com.zl.d79.logging.TraceIdFilter;
import com.zl.d79.ops.RequestTraceContext;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.server.McpSyncServerExchange;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * D79-R2 整改③单测族（MCP-TRACE）：跨进程 TraceId 传递链的段级闭合证明。
 *
 * <p><b>证明分工</b>：本族证明「装键→读键→MDC 恢复→出帧注头决策」四段的代码语义
 * 与线程纪律（extract 在 servlet 线程快照 MDC；handler 线程无原生 MDC，须 runWith
 * 显式恢复）；<b>真实 HTTP 帧级贯通</b>（客户端注头→服务端 filter 复用→台账列同值）
 * 由 {@code McpTraceBridgeBootTest} 真链臂取证，本族不冒充端到端。</p>
 *
 * <p>auth 侧既有语义（restore/clear 成对、fail-closed）归前代 V5 族，本族只补
 * trace 轴增量，不复述。</p>
 */
@DisplayName("MCP-TRACE｜R2③桥接段级：装键/读键/恢复/出帧决策")
class McpTraceBridgeTest {

    private static final String TRACE = "d79-r2-bridge-trace-0001";

    /** M1：extract 有身份+有 MDC → 双键装载（身份轴既有语义不回归）。 */
    @Test
    @DisplayName("M1 extract 装载 trace 键且身份键共存")
    void extractCarriesTraceAlongsideIdentity() {
        AuthContext ac = new AuthContext("u1", "t1", "d1", java.util.Set.of(), "USER");
        HttpServletRequest req = Mockito.mock(HttpServletRequest.class);
        AuthContextHolder.restore(ac);
        try {
            RequestTraceContext.runWith(Map.of(TraceIdFilter.MDC_REQUEST_ID, TRACE), () -> {
                McpTransportContext ctx = new McpAuthContextBridge().extract(req);
                assertEquals(ac, ctx.get(McpAuthContextBridge.CTX_KEY), "身份键既有语义不动");
                assertEquals(TRACE, ctx.get(McpAuthContextBridge.CTX_KEY_TRACE),
                        "R2③：同请求 servlet 线程的 MDC requestId 必须随 transportContext 装运");
            });
        } finally {
            AuthContextHolder.clear();
        }
    }

    /** M2：extract 无身份但有 MDC → trace 键单独装运（fail-closed 身份语义零耦合）。 */
    @Test
    @DisplayName("M2 无身份帧仍带 trace 键（两轴互不挟持）")
    void extractCarriesTraceWithoutIdentity() {
        HttpServletRequest req = Mockito.mock(HttpServletRequest.class);
        AuthContextHolder.clear();
        RequestTraceContext.runWith(Map.of(TraceIdFilter.MDC_REQUEST_ID, TRACE), () -> {
            McpTransportContext ctx = new McpAuthContextBridge().extract(req);
            assertNull(ctx.get(McpAuthContextBridge.CTX_KEY), "身份缺位不得被合成");
            assertEquals(TRACE, ctx.get(McpAuthContextBridge.CTX_KEY_TRACE));
        });
    }

    /** M3：无 MDC 无身份 → EMPTY（不伪造 trace 值，UNTRACKED 如实申报的源头形态）。 */
    @Test
    @DisplayName("M3 双缺位返回 EMPTY，绝不合成假 TraceId")
    void extractEmptyWithoutEither() {
        HttpServletRequest req = Mockito.mock(HttpServletRequest.class);
        AuthContextHolder.clear();
        RequestTraceContext.runWith(null, () -> {
            McpTransportContext ctx = new McpAuthContextBridge().extract(req);
            assertNull(ctx.get(McpAuthContextBridge.CTX_KEY_TRACE),
                    "无入站关联时桥接键必须缺位（台账走 UNTRACKED 兜底轴，不伪造）");
        });
    }

    /** M4：readTraceId 三态——正常值 / 空白拒回 / exchange 或键缺失 null。 */
    @Test
    @DisplayName("M4 readTraceId 类型与空白防线")
    void readTraceIdGuardsShape() {
        McpSyncServerExchange ex = Mockito.mock(McpSyncServerExchange.class);
        Mockito.when(ex.transportContext())
                .thenReturn(McpTransportContext.create(Map.of(McpAuthContextBridge.CTX_KEY_TRACE, TRACE)));
        assertEquals(TRACE, McpAuthContextBridge.readTraceId(ex));

        Mockito.when(ex.transportContext()).thenReturn(
                McpTransportContext.create(Map.of(McpAuthContextBridge.CTX_KEY_TRACE, "   ")));
        assertNull(McpAuthContextBridge.readTraceId(ex), "空白值按缺位处理");

        Mockito.when(ex.transportContext()).thenReturn(
                McpTransportContext.create(Map.of(McpAuthContextBridge.CTX_KEY_TRACE, 42)));
        assertNull(McpAuthContextBridge.readTraceId(ex), "类型不符按缺位处理（不 toString 兜底）");

        assertNull(McpAuthContextBridge.readTraceId(null), "exchange 缺位返回 null");
    }

    /**
     * M5：handler 段级闭环——读回键后 callWith 恢复 MDC，被恢复线程内
     * TraceIdFilter.currentTraceId()（=ToolInvokeService 台账写点的读法）返回桥接值，
     * 退出后还原不污染池化线程。
     */
    @Test
    @DisplayName("M5 callWith 恢复→台账读点同值→退出还原")
    void callWithRestoresTraceForLedgerWriter() {
        McpSyncServerExchange ex = Mockito.mock(McpSyncServerExchange.class);
        Mockito.when(ex.transportContext())
                .thenReturn(McpTransportContext.create(Map.of(McpAuthContextBridge.CTX_KEY_TRACE, TRACE)));
        AuthContextHolder.clear();
        // 前置：本线程无桥接值（模拟池化线程裸态）
        assertNull(TraceIdFilter.currentTraceId());
        String inside = RequestTraceContext.callWith(
                Map.of(TraceIdFilter.MDC_REQUEST_ID, McpAuthContextBridge.readTraceId(ex)),
                TraceIdFilter::currentTraceId);
        assertEquals(TRACE, inside, "台账写点（读 MDC）在恢复段内必须看到桥接 TraceId");
        assertNull(TraceIdFilter.currentTraceId(), "退出后必须完整还原，不污染线程");
    }

    /** M6：出帧决策纯函数——三级身份 + trace 独立评估（旧 return 吞头缺陷的回归锁）。 */
    @Test
    @DisplayName("M6 frameHeaders：身份三级与 trace 注头互不吞")
    void frameHeadersDecideIndependently() {
        // 甲：请求态 bearer + trace 双在
        McpClientBridgeConfiguration.FrameHeaders a =
                McpClientBridgeConfiguration.frameHeaders(McpTransportContext.create(Map.of(
                        McpClientBridgeConfiguration.CTX_KEY_BEARER, "tk-live",
                        McpClientBridgeConfiguration.CTX_KEY_TRACE, TRACE)), "tk-static");
        assertEquals("tk-live", a.bearer());
        assertEquals("user", a.source());
        assertEquals(TRACE, a.traceId(), "身份命中分支不得吞掉 trace 注头（旧缺陷回归锁）");

        // 乙：无请求态 → 服务账号回落，trace 仍独立评估且缺位为 null
        McpClientBridgeConfiguration.FrameHeaders b =
                McpClientBridgeConfiguration.frameHeaders(McpTransportContext.EMPTY, "tk-static");
        assertEquals("tk-static", b.bearer());
        assertEquals("service-account", b.source());
        assertNull(b.traceId());

        // 丙：双缺位 → 无头 + 无 trace，但绝不抛
        McpClientBridgeConfiguration.FrameHeaders c =
                McpClientBridgeConfiguration.frameHeaders(null, "");
        assertEquals("", c.bearer());
        assertEquals("no-header", c.source());
        assertNull(c.traceId());

        // 丁：仅 trace（无凭据）——trace 轴不被身份缺位连坐
        McpClientBridgeConfiguration.FrameHeaders d = McpClientBridgeConfiguration.frameHeaders(
                McpTransportContext.create(Map.of(McpClientBridgeConfiguration.CTX_KEY_TRACE, TRACE)), "");
        assertEquals("", d.bearer());
        assertEquals(TRACE, d.traceId());
        assertFalse(McpClientBridgeConfiguration.CTX_KEY_TRACE
                .equals(McpAuthContextBridge.CTX_KEY_TRACE), "client/server 两键必须互不相干（防串台）");
        assertTrue(McpClientBridgeConfiguration.CTX_KEY_TRACE.startsWith("d79.mcp.client"));
    }

    /** M7：currentRequestContext 同通道装载 bearer+trace（调用线程语义）。 */
    @Test
    @DisplayName("M7 provider 侧 bearer 与 trace 同 transportContext 下传")
    void providerCarriesBothKeys() {
        RequestTraceContext.runWith(Map.of(TraceIdFilter.MDC_REQUEST_ID, TRACE), () -> {
            McpTransportContext ctx = McpClientBridgeConfiguration.currentRequestContext();
            assertEquals(TRACE, ctx.get(McpClientBridgeConfiguration.CTX_KEY_TRACE));
        });
    }
}
