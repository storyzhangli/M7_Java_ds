package com.zl.d80.ratelimit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zl.d80.service.AiChatService;
import com.zl.d80.service.ChatInvocation;
import com.zl.d80.service.DeepSeekAiChatService;
import com.zl.d80.service.ThinkingSettings;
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
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;

import javax.sql.DataSource;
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
import java.sql.Statement;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * D80-R1 模型舱壁真装配臂（RB2-M）：{@code app.ai.mode=deepseek} 上下文下的 service 挂点验证。
 *
 * <p><b>为什么单独立类</b>：mock 档 HTTP 主链的 AiChatService 由 MockAiChatService 承接
 * （ADR-D80-04 关断申报），{@code /api/v1/equipment/chat} 不经 DeepSeekAiChatService——
 * {@code RateLimitBootTest} boot-03 实测占位后请求仍 code=200，证明在 mock 档占 model
 * 许可验 HTTP 拒绝是形制错误。真实服务挂点必须在真实选型（mode=deepseek）下验证。</p>
 *
 * <p><b>零真实网络纪律</b>（DeepSeek 最小调用原则）：拒绝发生在
 * {@code acquireModelSlot}（源码锚点 chat(ChatInvocation,...) L269，先于
 * {@code chatModel.call}）——占位→请求→4291→释放全链路<b>零 DeepSeek API 消耗</b>；
 * 流式臂只断言冷态不占位、不订阅（订阅=真实调用，违纪律；订阅后占位与三路释放轴
 * 归单元族 M4 的 Mock ChatModel 账，两账分开）。</p>
 *
 * <p><b>门与夹具</b>：整类需 {@code D80_BOOT_RUN=true} 与 {@code AI_API_KEY}
 * （bean 构造 {@code Assert.hasText} + validateCredential，缺 key 时整类 skipped 并在
 * 验收报告注明，不伪造装配证据）。鉴权走真实 two_auth_principal 夹具——boot-04 实证
 * 无身份请求先撞 4001 AUTH_REQUIRED 的 history 可信身份闸（D76 机制零削弱，本臂绕不开
 * 也不应绕），带真 token 才能抵达模型挂点。合成身份 {@code d80-r1-m} 前缀当代归零；
 * token 明文只存活进程内存。</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@EnabledIfEnvironmentVariable(named = "D80_BOOT_RUN", matches = "true")
@EnabledIfEnvironmentVariable(named = "AI_API_KEY", matches = ".+")
@TestPropertySource(properties = {
        "server.port=9095",
        "app.ai.mode=deepseek",
        "app.access.enabled=true",
        "app.tool.enabled=false",
        "app.rate-limit.enabled=true",
        "app.rate-limit.api-window-seconds=600",
        "app.rate-limit.api-limit-per-window=50",
        "app.rate-limit.model-permits=1",
        "app.rate-limit.sse-permits=4",
        "app.rate-limit.bulkhead-wait-millis=0",
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.MethodName.class)
@DisplayName("RB2-M｜真装配：deepseek 档模型舱壁 HTTP 拒绝/归还/流式冷态不占位（零真实网络）")
class RateLimitModelGateBoot {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String BASE = "http://127.0.0.1:9095";
    private static final String PREFIX = "d80-r1-m";
    private static final Path EVIDENCE =
            Paths.get("..", "..", "docs", "evidence", "D80", "test-results", "ratelimit");

    /** 真鉴权夹具 token（内存态，禁落盘）：无身份请求先撞 4001，到不了模型闸。 */
    private static String gateToken;

    private static HttpClient http;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private AiChatService aiChatService;

    @Autowired
    private BulkheadGuard guard;

    @BeforeAll
    void setUp() throws Exception {
        http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        Files.createDirectories(EVIDENCE);
        purge();
        byte[] buf = new byte[32];
        new java.security.SecureRandom().nextBytes(buf);
        gateToken = java.util.HexFormat.of().formatHex(buf);
        String sql = "INSERT INTO two_auth_principal (token_sha256, user_id, tenant_id, dept_id,"
                + " device_scopes, role, enabled, expires_at)"
                + " VALUES (SHA2(?, 256), ?, ?, ?, CAST(? AS JSON), ?, 1, DATE_ADD(NOW(), INTERVAL 1 DAY))";
        try (Connection c = dataSource.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, gateToken);
            ps.setString(2, PREFIX + "-user");
            ps.setString(3, PREFIX + "tenant");
            ps.setString(4, PREFIX + "dept");
            ps.setString(5, "[\"" + PREFIX + "eq-1\"]");
            ps.setString(6, "USER");
            ps.executeUpdate();
        }
        assertEquals(1, authRows(), "夹具身份必须落库 1 行（D76 真实鉴权面，非旁路）");
    }

    @AfterAll
    void releaseCheckAndPurge() throws Exception {
        purge();
        // 资源归还验收轴：无论臂内成败，退出时 model 许可必须满额（泄漏即红）
        assertEquals(1, guard.available(RateLimitConfiguration.LAYER_MODEL),
                "模型许可必须全部归还（RB2-M 出口自检）");
        assertEquals(0, authRows(), "当代清理：夹具身份必须归零");
    }

    private void purge() throws Exception {
        try (Connection c = dataSource.getConnection(); Statement st = c.createStatement()) {
            st.executeUpdate("DELETE FROM two_mainline_step WHERE trace_id LIKE '" + PREFIX + "%'");
            st.executeUpdate("DELETE FROM two_route_decision WHERE trace_id LIKE '" + PREFIX + "%'");
            st.executeUpdate("DELETE FROM chat_message WHERE tenant_id LIKE '" + PREFIX + "%'");
            st.executeUpdate("DELETE FROM chat_session WHERE tenant_id LIKE '" + PREFIX + "%'");
            st.executeUpdate("DELETE FROM chat_message WHERE session_id IN (SELECT session_id FROM"
                    + " chat_session WHERE owner_id='dev-user' AND tenant_id IS NULL"
                    + " AND created_at >= CURDATE())");
            st.executeUpdate("DELETE FROM chat_session WHERE owner_id='dev-user' AND tenant_id IS NULL"
                    + " AND created_at >= CURDATE()");
            st.executeUpdate("DELETE FROM two_auth_principal WHERE user_id LIKE '" + PREFIX + "%'");
        }
    }

    private int authRows() throws Exception {
        try (Connection c = dataSource.getConnection(); Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT COUNT(*) FROM two_auth_principal WHERE user_id LIKE '" + PREFIX + "%'")) {
            rs.next();
            return rs.getInt(1);
        }
    }

    // ==================== 臂 ====================

    @Test
    @DisplayName("MG1 真装配证据：容器 AiChatService=DeepSeekAiChatService 且许可初值满额")
    void mg1_realAssemblyEvidence() {
        assertTrue(aiChatService instanceof DeepSeekAiChatService,
                "mode=deepseek 下必须装配真实服务，实=" + aiChatService.getClass().getName());
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("bean", aiChatService.getClass().getName());
        row.put("modelPermits", 1);
        row.put("availableBefore", guard.available(RateLimitConfiguration.LAYER_MODEL));
        writeEvidence("40-mg1-assembly.json", row);
    }

    @Test
    @DisplayName("MG2 占位中真鉴权 HTTP→4291+X-Rate-Layer=model+fail-fast（拒绝先于模型调用，零网络）")
    void mg2_httpDeniedWhileHeld() throws Exception {
        BulkheadGuard.Lease held = guard.tryAcquire(RateLimitConfiguration.LAYER_MODEL);
        assertNotNull(held, "夹具占位必须成功（model-permits=1）");
        try {
            // 端点必须 /api/v1/ai/chat（ChatController→orchestrator→aiChatService.chat
            // (invocation,...)＝挂点链）。boot-06 实证 /api/v1/equipment/chat 主链由
            // 确定性规则引擎直接成答（mode=rules, model=deterministic-equipment-rules），
            // 不经模型 service——设备问答无模型环。4001 history 闸由真 token 夹具满足。
            long t0 = System.nanoTime();
            HttpResponse<String> resp = post("/api/v1/ai/chat", JSON.writeValueAsString(Map.of(
                    "message", PREFIX + "-mg2 模型闸演练",
                    "retrieveEnabled", false)));
            long millis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - t0);
            JsonNode j = JSON.readTree(resp.body());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("status", resp.statusCode());
            row.put("elapsedMillis", millis);
            row.put("rateLayer", resp.headers().firstValue("X-Rate-Layer").orElse(""));
            row.put("retryAfter", resp.headers().firstValue("Retry-After").orElse(""));
            row.put("body", brief(resp.body()));
            writeEvidence("41-mg2-denied.json", row);
            assertEquals(200, resp.statusCode(), "统一 HTTP 200 契约");
            assertEquals(4291, j.path("code").asInt(),
                    "真实服务挂点必须拒绝，实=" + brief(resp.body()));
            assertEquals("model", resp.headers().firstValue("X-Rate-Layer").orElse(""),
                    "拒绝必须可定位 model 层（观测头轴，响应体维持固定安全消息）");
            assertTrue(millis < 2_000, "fail-fast：实测=" + millis + "ms（无排队占坑）");
        } finally {
            held.close();
        }
        assertEquals(1, guard.available(RateLimitConfiguration.LAYER_MODEL), "finally 归还后满额");
    }

    @Test
    @DisplayName("MG3 流式冷态：Flux 返回未订阅=许可零消耗（不订阅=零网络；订阅/释放轴见单元 M4）")
    void mg3_streamColdNoAcquire() {
        DeepSeekAiChatService service = (DeepSeekAiChatService) aiChatService;
        var flux = service.streamChat(new ChatInvocation(null,
                PREFIX + "-mg3", List.of()), ThinkingSettings.legacyDefault());
        assertEquals(1, guard.available(RateLimitConfiguration.LAYER_MODEL),
                "cold Flux 不得提前占位（Flux.using 订阅期取位形制）");
        writeEvidence("42-mg3-stream.json", Map.of(
                "assertions", "cold=1；subscribe/dispose 轴移交单元 M4（零真实网络纪律）"));
    }

    // ==================== helpers ====================

    private static HttpResponse<String> post(String path, String body) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create(BASE + path))
                .timeout(Duration.ofSeconds(25))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .header("Authorization", "Bearer " + gateToken)
                .header("X-Request-Id", PREFIX + "-" + System.nanoTime())
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static void writeEvidence(String name, Object payload) {
        try {
            Files.writeString(EVIDENCE.resolve(name),
                    JSON.writerWithDefaultPrettyPrinter().writeValueAsString(payload),
                    StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("证据写入失败: " + name, e);
        }
    }

    private static String brief(String s) {
        if (s == null) {
            return "null";
        }
        return s.length() <= 300 ? s : s.substring(0, 300) + "...(len=" + s.length() + ")";
    }
}
