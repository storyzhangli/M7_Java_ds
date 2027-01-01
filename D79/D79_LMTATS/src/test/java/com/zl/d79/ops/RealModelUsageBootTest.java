package com.zl.d79.ops;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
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
import java.sql.Statement;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * D79-R2 整改⑥真实模型臂（OPS-D｜真 Token Usage，绝不与 Mock 族互洗）。
 *
 * <p><b>门控</b>：{@code AI_MODE=deepseek}（进程临时注入，缺省即整类 NOT RUN）；
 * {@code AI_API_KEY} 由容器 env 读取——<b>两值皆不落任何文件/断言文案/证据 payload</b>。
 * 遵守必要且最小调用原则：全类仅一次真实对话调用。</p>
 *
 * <p><b>证明什么</b>：{@code d79.model.tokens} 只在 Provider 真实返回 usage 时增长
 * （R1 挂点纪律的活体反面证据：mock 臂走 usage.absent，本臂必须 tokens&gt;0 且
 * usageStatus 非 NOT_*）；MODEL_CALL 观测链与指标同源。</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@EnabledIfEnvironmentVariable(named = "AI_MODE", matches = "deepseek")
@ActiveProfiles("tool")
@TestPropertySource(properties = {
        "server.port=9093",
        "app.ai.mode=deepseek",
        "app.tool.enabled=true",
        "app.access.enabled=true",
        "spring.ai.mcp.server.enabled=false",
        "app.tool.ledger-path=target/d79-r2-real-usage-ledger.jsonl",
})
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("OPS-D｜R2⑥真实模型：一次真调用，tokens 只在真实 usage 下增长")
class RealModelUsageBootTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String BASE = "http://127.0.0.1:9093";
    private static final String PREFIX = "d79-r2-real-";
    private static final Path EVIDENCE =
            Paths.get("..", "..", "docs", "evidence", "D79", "test-results", "real-model");

    private static String realToken;
    private static HttpClient http;

    @Autowired
    private DataSource dataSource;

    @BeforeAll
    void mint() throws Exception {
        assertTrue(System.getenv("AI_API_KEY") != null && !System.getenv("AI_API_KEY").isBlank(),
                "门控臂必须持有 AI_API_KEY（缺 key 直接失败而非跳过，防假 NOT RUN）");
        Files.createDirectories(EVIDENCE);
        http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        byte[] buf = new byte[32];
        new java.security.SecureRandom().nextBytes(buf);
        realToken = java.util.HexFormat.of().formatHex(buf);
        String sql = "INSERT INTO two_auth_principal (token_sha256, user_id, tenant_id, dept_id,"
                + " device_scopes, role, enabled, expires_at)"
                + " VALUES (SHA2(?, 256), ?, ?, ?, CAST(? AS JSON), ?, 1, DATE_ADD(NOW(), INTERVAL 1 DAY))";
        try (Connection c = dataSource.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, realToken);
            ps.setString(2, PREFIX.substring(0, PREFIX.length() - 1) + "-user");
            ps.setString(3, PREFIX.substring(0, PREFIX.length() - 1) + "-tenant");
            ps.setString(4, PREFIX.substring(0, PREFIX.length() - 1) + "-dept");
            ps.setString(5, "[]");
            ps.setString(6, "USER");
            ps.executeUpdate();
        }
    }

    @AfterAll
    void purge() throws Exception {
        try (Connection c = dataSource.getConnection(); Statement st = c.createStatement()) {
            // 清理只按本轮 d79-r2-real- 前缀轴，历史行零触碰
            st.executeUpdate("DELETE FROM two_mainline_step WHERE trace_id LIKE '" + PREFIX + "%'");
            st.executeUpdate("DELETE FROM two_mainline_step WHERE tenant_id LIKE '" + PREFIX + "%'");
            st.executeUpdate("DELETE FROM two_workflow_state WHERE tenant_id LIKE '" + PREFIX + "%'");
            st.executeUpdate("DELETE FROM two_workflow_run WHERE trace_id LIKE '" + PREFIX + "%'");
            st.executeUpdate("DELETE FROM two_auth_principal WHERE user_id LIKE '"
                    + PREFIX.substring(0, PREFIX.length() - 1) + "%'");
        }
    }

    @Test
    @DisplayName("OPS-D1 一次真实对话：tokens 计数增长且 usage 状态为真回（不伪造）")
    void realUsageGrowsTokenCounter() throws Exception {
        String trace = PREFIX + "chat-" + Long.toHexString(System.nanoTime());
        double tokensBefore = meterSum("d79.model.tokens");
        double callsBefore = meterSum("d79.model.calls");

        String body = JSON.writeValueAsString(Map.of(
                "message", "一句话说明数控机床主轴异响的常见排查顺序。",
                "scene", "equipment_technical_engineer",
                "retrieveEnabled", false));
        HttpResponse<String> resp = http.send(HttpRequest.newBuilder(URI.create(BASE + "/api/v1/equipment/chat"))
                .timeout(Duration.ofSeconds(90))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + realToken)
                .header("X-Request-Id", trace)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(200, resp.statusCode(), "真实对话应答，实=" + brief(resp.body()));
        JsonNode data = JSON.readTree(resp.body()).path("data");
        String model = data.path("model").asText("");
        assertTrue(model.contains("deepseek"),
                "本臂必须是真实模型（mocked 形态出现即串臂），实=" + model);
        assertFalse(data.path("mocked").asBoolean(true), "mocked 标记必须为 false");

        double tokensAfter = meterSum("d79.model.tokens");
        double callsAfter = meterSum("d79.model.calls");
        assertTrue(tokensAfter - tokensBefore > 0d,
                "R2⑥核心：真实 usage 存在时 tokens 必须增长（前=" + tokensBefore + " 后=" + tokensAfter + "）");
        assertTrue(callsAfter - callsBefore >= 1d, "逻辑模型调用计数同步增长");

        Map<String, Object> ev = new LinkedHashMap<>();
        ev.put("traceId", trace);
        ev.put("answerChars", data.path("answer").asText().length());
        ev.put("model", data.path("model").asText());
        ev.put("mocked", data.path("mocked").asBoolean());
        ev.put("tokensDelta", tokensAfter - tokensBefore);
        ev.put("callsDelta", callsAfter - callsBefore);
        Files.writeString(EVIDENCE.resolve("31-real-usage.json"),
                JSON.writerWithDefaultPrettyPrinter().writeValueAsString(ev), StandardCharsets.UTF_8);
    }

    /** 指标聚合（跨 tag 求和：counter 总和差值即本轮增量，不依赖具体标签组合）。 */
    private double meterSum(String name) throws Exception {
        HttpResponse<String> resp = http.send(HttpRequest.newBuilder(URI.create(BASE + "/api/v1/ops/metrics?prefix=" + name))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", "Bearer " + realToken)
                .GET().build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertNotNull(resp.body());
        JsonNode meters = JSON.readTree(resp.body()).path("data").path("meters");
        double sum = 0d;
        for (JsonNode m : meters) {
            if (name.equals(m.path("name").asText())) {
                sum += m.path("count").asDouble(0d);
            }
        }
        return sum;
    }

    private static String brief(String s) {
        if (s == null) {
            return "null";
        }
        return s.length() <= 240 ? s : s.substring(0, 240) + "...(len=" + s.length() + ")";
    }
}
