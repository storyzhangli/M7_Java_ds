package com.zl.d79.ops;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import javax.sql.DataSource;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * D79-R2 整改族（OPS-C｜真链桥接）：同一 TraceId 贯通 API→Workflow 步骤台账→MCP→工具台账。
 *
 * <p><b>证明什么</b>（门控 {@code D79_BOOT_RUN=true}，Mock 族不冒充本臂结论）：
 * <ol>
 *   <li>整改③：业务 TraceId 经 HTTP 请求头（MCP 协议元数据）入站 → transportContext 桥接
 *       → handler 线程 MDC 恢复 → <b>工具台账 traceId 列 = 入站头值</b>（真帧真账，
 *       取代 R1 的 UNTRACKED 申报）；无头臂走 filter 自造值并与响应头回显内部一致。</li>
 *   <li>整改①②⑥：一次真实 chat 请求的 mainline 步骤台账按同一 trace_id 可还原
 *       <b>执行顺序（step_seq）、各步耗时（started_at/finished_at）、失败位置
 *       （failure_code 列）</b>——查询样例即证据，原始行落盘 test-results。</li>
 *   <li>整改⑤：本族每一臂的原始帧/原始行/原始台账 JSONL 行直接写
 *       {@code docs/evidence/D79/test-results/bridge/}（报告只引用真实存在的文件）。</li>
 * </ol>
 *
 * <p><b>纪律</b>：合成身份/会话/设备全部 {@code d79-r2-} 前缀，当代清理归零；
 * 只动 two_auth_principal 夹具行与本轮 chat 产生的 two_mainline_step／
 * two_workflow_state／two_workflow_run 中 session_id 前缀行，禁 DROP/TRUNCATE/ALTER；
 * token 明文只存活于进程内存与请求头。</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@EnabledIfEnvironmentVariable(named = "D79_BOOT_RUN", matches = "true")
@ActiveProfiles("tool")
@TestPropertySource(properties = {
        "server.port=9092",
        "spring.ai.mcp.server.enabled=true",
        "app.tool.enabled=true",
        "app.access.enabled=true",
        "app.ai.mode=mock",
        "app.tool.ledger-path=target/d79-r2-bridge-ledger.jsonl",
})
@Import(OpsTraceBridgeBootTest.BridgeFixture.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.MethodName.class)
@DisplayName("OPS-C｜R2 真链：MCP 桥接 TraceId 进台账 + mainline 步骤同 trace 还原")
class OpsTraceBridgeBootTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String BASE = "http://127.0.0.1:9092";
    private static final String MCP_PATH = "/api/v1/mcp";
    private static final String PREFIX = "d79-r2-";
    private static final String DEVICE = PREFIX + "eq-1";
    private static final Path LEDGER = Paths.get("target", "d79-r2-bridge-ledger.jsonl");
    private static final Path EVIDENCE =
            Paths.get("..", "..", "docs", "evidence", "D79", "test-results", "bridge");

    /** 本轮进程内 token 明文（只存活于内存与请求头，禁落任何文件）。 */
    private static String bridgeToken;
    private static HttpClient http;
    private static int rpcId = 100;

    @Autowired
    private DataSource dataSource;

    /** 知识域三件按前代只读臂形制 mock（本族不验证检索，隔离向量库依赖）。 */
    @TestConfiguration
    static class BridgeFixture {
        @Bean
        @org.springframework.context.annotation.Primary
        com.zl.d79.knowledge.retrieval.service.SimilarityRetrievalService stubSimilarity() {
            return org.mockito.Mockito.mock(
                    com.zl.d79.knowledge.retrieval.service.SimilarityRetrievalService.class);
        }

        @Bean
        @org.springframework.context.annotation.Primary
        com.zl.d79.knowledge.vectorindex.service.VectorReconciliationService stubRecon() {
            return org.mockito.Mockito.mock(
                    com.zl.d79.knowledge.vectorindex.service.VectorReconciliationService.class);
        }

        @Bean
        @org.springframework.context.annotation.Primary
        com.zl.d79.knowledge.vectorindex.service.DocumentVectorIndexService stubDocIndex() {
            return org.mockito.Mockito.mock(
                    com.zl.d79.knowledge.vectorindex.service.DocumentVectorIndexService.class);
        }
    }

    // ==================== 夹具与证据目录 ====================

    @BeforeAll
    void setUp() throws Exception {
        http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        Files.createDirectories(EVIDENCE);
        purgeAll();
        assertEquals(0, authRows(), "前态：d79-r2- 身份行必须为 0");
        byte[] buf = new byte[32];
        new java.security.SecureRandom().nextBytes(buf);
        bridgeToken = java.util.HexFormat.of().formatHex(buf);
        String sql = "INSERT INTO two_auth_principal (token_sha256, user_id, tenant_id, dept_id,"
                + " device_scopes, role, enabled, expires_at)"
                + " VALUES (SHA2(?, 256), ?, ?, ?, CAST(? AS JSON), ?, 1, DATE_ADD(NOW(), INTERVAL 1 DAY))";
        try (Connection c = dataSource.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, bridgeToken);
            ps.setString(2, PREFIX + "bridge-user");
            ps.setString(3, PREFIX + "tenant");
            ps.setString(4, PREFIX + "dept");
            ps.setString(5, "[\"" + DEVICE + "\"]");
            ps.setString(6, "USER");
            ps.executeUpdate();
        }
        assertEquals(1, authRows());
    }

    @AfterAll
    void tearDownAndIndex() throws Exception {
        purgeAll();
        // 残留自证 + 证据索引（含本目录实际文件清单，验收第⑤项的可访问性锚）
        Map<String, Object> idx = new LinkedHashMap<>();
        idx.put("residualAuthRows", authRows());
        idx.put("residualStepRows", stepRowsBySession());
        List<String> files = new ArrayList<>();
        try (var st = Files.list(EVIDENCE)) {
            st.forEach(p -> files.add(p.getFileName().toString()));
        }
        idx.put("evidenceFiles", files);
        Files.writeString(EVIDENCE.resolve("00-index.json"),
                JSON.writerWithDefaultPrettyPrinter().writeValueAsString(idx), StandardCharsets.UTF_8);
        assertEquals(0, authRows(), "当代清理：身份夹具必须归零");
        assertEquals(0, stepRowsBySession(), "当代清理：本轮步骤行必须归零");
    }

    private void purgeAll() throws Exception {
        try (Connection c = dataSource.getConnection(); Statement st = c.createStatement()) {
            st.executeUpdate("DELETE FROM two_mainline_step WHERE session_id LIKE '" + PREFIX + "%'");
            // state 行 session 可为空（无会话入口），归属轴按 tenant/trace 双前缀收
            st.executeUpdate("DELETE FROM two_workflow_state WHERE tenant_id LIKE '" + PREFIX + "%'");
            st.executeUpdate("DELETE FROM two_workflow_state WHERE trace_id LIKE '" + PREFIX + "%'");
            // run 表无 session 列（15 列实查在册，留痕 temp_docs/R2Cols.jsh）——按本轮 trace 前缀归零
            st.executeUpdate("DELETE FROM two_workflow_run WHERE trace_id LIKE '" + PREFIX + "%'");
            st.executeUpdate("DELETE FROM two_mainline_step WHERE trace_id LIKE '" + PREFIX + "%'");
            st.executeUpdate("DELETE FROM two_auth_principal WHERE user_id LIKE '" + PREFIX + "%'");
            // 路由台账与 chat 会话是 chat 主链的库面副作用（full-01 实测污染：route+4、
            // 未归属会话行破坏 AccessAssembly 历史基线）——路由按本轮 trace 前缀、
            // 会话按「owner=dev-user ∧ 未归属 ∧ 本轮时间窗」双保险轴清理，历史行零触碰。
            st.executeUpdate("DELETE FROM two_route_decision WHERE trace_id LIKE '" + PREFIX + "%'");
            st.executeUpdate("DELETE FROM chat_message WHERE tenant_id LIKE '" + PREFIX + "%'");
            st.executeUpdate("DELETE FROM chat_message WHERE session_id IN (SELECT session_id FROM"
                    + " chat_session WHERE owner_id='dev-user' AND tenant_id IS NULL"
                    + " AND created_at >= CURDATE())");
            st.executeUpdate("DELETE FROM chat_session WHERE owner_id='dev-user' AND tenant_id IS NULL"
                    + " AND created_at >= CURDATE()");
        }
        Files.deleteIfExists(LEDGER);
    }

    private int authRows() throws Exception {
        try (Connection c = dataSource.getConnection(); Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT COUNT(*) FROM two_auth_principal WHERE user_id LIKE '" + PREFIX + "%'")) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private int stepRowsBySession() throws Exception {
        try (Connection c = dataSource.getConnection(); Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT COUNT(*) FROM two_mainline_step WHERE trace_id LIKE '" + PREFIX + "%'")) {
            rs.next();
            return rs.getInt(1);
        }
    }

    // ==================== BT1（R2③核心）：入站 TraceId 进工具台账 ====================

    @Test
    @DisplayName("BT1 MCP 真帧：X-Request-Id 入站头 → transportContext → handler MDC → 台账 traceId 同值")
    void bt1_inboundTraceReachesToolLedger() throws Exception {
        String trace = PREFIX + "trace-" + Long.toHexString(System.nanoTime());
        HttpResponse<String> init = post(MCP_PATH, rpc("initialize", Map.of(
                "protocolVersion", "2025-06-18",
                "capabilities", Map.of(),
                "clientInfo", Map.of("name", "d79-r2-bridge", "version", "1.0"))), trace, null);
        assertEquals(200, init.statusCode(), "握手必须成功，实=" + brief(init.body()));
        String session = init.headers().firstValue("Mcp-Session-Id").orElse(null);
        assertNotNull(session, "会话号必须就位");
        saveEvidence("11-mcp-initialize.json", Map.of(
                "requestIdSent", trace,
                "responseStatus", init.statusCode(),
                "sessionIssued", session != null,
                "body", brief(init.body())));

        int before = ledgerLineCount();
        HttpResponse<String> call = post(MCP_PATH, rpc("tools/call", Map.of(
                "name", "get_device_status",
                "arguments", Map.of("deviceId", DEVICE))), trace, session);
        JsonNode frame = JSON.readTree(bodyOf(call));
        saveEvidence("12-mcp-tools-call.json", Map.of(
                "requestIdSent", trace,
                "responseStatus", call.statusCode(),
                "frame", frame.toString()));
        assertTrue(frame.has("result"), "tools/call 必须成帧返回，实=" + brief(frame.toString()));

        List<String> lines = Files.readAllLines(LEDGER, StandardCharsets.UTF_8);
        assertTrue(lines.size() > before, "本轮调用必须新增台账行（账本=" + LEDGER + "）");
        JsonNode row = JSON.readTree(lines.get(lines.size() - 1));
        saveEvidence("13-ledger-line.json", Map.of(
                "rawLine", row.toString(),
                "assertion", "traceId == inbound X-Request-Id"));
        assertEquals(trace, row.path("traceId").asText(),
                "R2③核心断言：台账 traceId 必须等于入站请求头值（跨线程桥接通达写点）");
        assertEquals("get_device_status", row.path("toolName").asText());
        assertNotNull(row.path("requestId").asText(null), "台账自造 requestId 列保持独立语义");
        assertTrue(!row.path("requestId").asText().equals(trace),
                "requestId（自造）与 traceId（桥接）两列语义必须可分辨");
    }

    // ==================== BT2（诚实臂）：无入站头 → filter 自造值与响应头一致 ====================

    @Test
    @DisplayName("BT2 无入站 trace 头：服务端自造值并回显，台账与回显内部一致（不伪造客户端关联）")
    void bt2_absentHeaderStaysHonest() throws Exception {
        HttpResponse<String> init = post(MCP_PATH, rpc("initialize", Map.of(
                "protocolVersion", "2025-06-18",
                "capabilities", Map.of(),
                "clientInfo", Map.of("name", "d79-r2-nohdr", "version", "1.0"))), null, null);
        assertEquals(200, init.statusCode());
        String session = init.headers().firstValue("Mcp-Session-Id").orElse(null);
        assertNotNull(session);

        int before = ledgerLineCount();
        HttpResponse<String> call = post(MCP_PATH, rpc("tools/call", Map.of(
                "name", "get_device_status",
                "arguments", Map.of("deviceId", DEVICE))), null, session);
        String generated = call.headers().firstValue("X-Request-Id").orElse(null);
        assertNotNull(generated, "TraceIdFilter 必须为无头请求自造并回写");
        List<String> lines = Files.readAllLines(LEDGER, StandardCharsets.UTF_8);
        assertTrue(lines.size() > before);
        JsonNode row = JSON.readTree(lines.get(lines.size() - 1));
        saveEvidence("14-nohdr-consistency.json", Map.of(
                "echoedHeader", generated,
                "ledgerTraceId", row.path("traceId").asText()));
        assertEquals(generated, row.path("traceId").asText(),
                "无入站头时台账=filter 自造值（同请求内一致），不得复用其他请求的 id");
    }

    // ==================== BT3（R2①②⑥）：chat 全链同 trace 还原步骤台账 ====================

    @Test
    @DisplayName("BT3 chat 真请求：two_mainline_step 按同一 trace_id 还原步序/耗时/失败位")
    void bt3_mainlineStepsReconstructableByTrace() throws Exception {
        String trace = PREFIX + "ml-" + Long.toHexString(System.nanoTime());
        String body = JSON.writeValueAsString(Map.of(
                "message", "查询设备 " + DEVICE + " 状态",
                "scene", "equipment_customer_service",
                "retrieveEnabled", false));
        HttpResponse<String> resp = postJson("/api/v1/equipment/chat", body, trace);
        assertEquals(200, resp.statusCode(), "chat 必须成答，实=" + brief(resp.body()));
        String echoed = resp.headers().firstValue("X-Request-Id").orElse(null);
        assertEquals(trace, echoed, "响应头回显必须复用入站 trace（API 环锚点）");
        saveEvidence("21-chat-response.json", Map.of(
                "traceSent", trace,
                "echoed", String.valueOf(echoed),
                "body", brief(resp.body())));

        List<Map<String, Object>> rows = query(
                "SELECT step_seq, node_code, phase_code, stage_code, verdict_code,"
                        + " failure_code, started_at, finished_at FROM two_mainline_step"
                        + " WHERE trace_id = ? ORDER BY step_seq ASC", trace);
        assertTrue(rows.size() >= 2,
                "同一 trace 必须落多步（实=" + rows.size() + " 行；步台账开关或写链断裂即失败）");
        saveEvidence("22-mainline-steps.json", Map.of(
                "traceId", trace, "rowCount", rows.size(), "rows", rows));

        int prevSeq = 0; // 台账步序为 1 基（首行实查 step_seq=1，见 22-mainline-steps.json）
        for (Map<String, Object> r : rows) {
            // query() 已把列值统一 String 化（证据文件形制），步序按字符串数值解析
            int seq = Integer.parseInt(String.valueOf(r.get("step_seq")));
            assertEquals(prevSeq + 1, seq, "step_seq 必须严格连续递增（执行顺序可还原）");
            prevSeq = seq;
            assertNotNull(r.get("node_code"), "每步 node_code 必填");
            assertNotNull(r.get("phase_code"), "每步 phase_code 必填");
            assertNotNull(r.get("started_at"), "每步 started_at 必填（R2②耗时要素）");
            assertNotNull(r.get("finished_at"), "每步 finished_at 必填（R2②耗时要素）");
            assertNotNull(r.get("verdict_code"), "每步 verdict_code 必填（状态要素收口）");
        }
        // 失败位置要素：列必须在查询面可见（正常链 failure_code 允许空值，缺列即结构漂移）
        assertTrue(rows.get(0).containsKey("failure_code"), "failure_code 列必须随步台账可还原");
    }

    // ==================== helpers ====================

    private HttpResponse<String> post(String path, String reqBody, String trace, String session)
            throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(BASE + path))
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json, text/event-stream")
                .header("Authorization", "Bearer " + bridgeToken)
                .POST(HttpRequest.BodyPublishers.ofString(reqBody, StandardCharsets.UTF_8));
        if (trace != null) {
            b.header("X-Request-Id", trace);
        }
        if (session != null) {
            b.header("Mcp-Session-Id", session);
        }
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> postJson(String path, String reqBody, String trace) throws Exception {
        return post(path, reqBody, trace, null);
    }

    private static String rpc(String method, Map<String, Object> params) throws Exception {
        return JSON.writeValueAsString(Map.of(
                "jsonrpc", "2.0", "id", String.valueOf(++rpcId), "method", method, "params", params));
    }

    /** STREAMABLE 应答可能 SSE 分帧：取最后一个 data 载荷。 */
    private static String bodyOf(HttpResponse<String> r) throws IOException {
        String raw = r.body() == null ? "" : r.body().trim();
        if (raw.contains("data:")) {
            String[] lines = raw.split("\n");
            for (int i = lines.length - 1; i >= 0; i--) {
                String l = lines[i].trim();
                if (l.startsWith("data:")) {
                    return l.substring(5).trim();
                }
            }
        }
        return raw;
    }

    private int ledgerLineCount() throws IOException {
        return Files.exists(LEDGER)
                ? Files.readAllLines(LEDGER, StandardCharsets.UTF_8).size() : 0;
    }

    private List<Map<String, Object>> query(String sql, String arg) throws Exception {
        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection c = dataSource.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, arg);
            try (ResultSet rs = ps.executeQuery()) {
                ResultSetMetaData md = rs.getMetaData();
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int i = 1; i <= md.getColumnCount(); i++) {
                        Object v = rs.getObject(i);
                        row.put(md.getColumnLabel(i).toLowerCase(),
                                v == null ? null : String.valueOf(v));
                    }
                    out.add(row);
                }
            }
        }
        return out;
    }

    private static void saveEvidence(String name, Object payload) throws IOException {
        Files.writeString(EVIDENCE.resolve(name),
                JSON.writerWithDefaultPrettyPrinter().writeValueAsString(payload),
                StandardCharsets.UTF_8);
    }

    private static String brief(String s) {
        if (s == null) {
            return "null";
        }
        return s.length() <= 300 ? s : s.substring(0, 300) + "...(len=" + s.length() + ")";
    }
}
