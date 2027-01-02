package com.zl.d80.ops;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zl.d80.ops.controller.OpsMetricsController;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 上代-R1 观测链路真实 HTTP 取证族（OPS-B 臂，门控 {@code D80_BOOT_RUN=true}）。
 *
 * <p><b>为什么必须真 boot</b>：OBS2 族证明的是「挂点代码在位且增量正确」；
 * 「一个真实 HTTP 请求过 {@code TraceIdFilter → AuthContextFilter → ControllerAccessLogAspect
 * → OpsMetrics → 快照端点}」的完整容器链路，只有起真容器打真请求才能取证
 * （与 SR2-B 同一取向，Mock 不冒充真实链）。本族查询 {@code /api/v1/ops/metrics}
 * 的动作本身会被 API 环切面计数——快照里出现自己的计数即链路闭合的自反证据。</p>
 *
 * <p><b>身份纪律（实测校正）</b>：{@code /api/v1/**} 全量过 {@code AuthContextFilter}
 * Bearer 闸（首轮取证实测：无凭据请求被拒、body 无 data），故本族沿 SR2-B 形制注入
 * 合成身份：{@code two_auth_principal} 行 {@code d80-ops-} 前缀，token 明文只存在于
 * 本进程内存与请求头（库内 SHA2(?,256) 摘要），{@code @AfterAll} 按前缀清理，
 * 不触碰任何历史行，禁 DROP/TRUNCATE/ALTER。</p>
 *
 * <p><b>门控纪律</b>：默认轮未执行记 {@code NOT RUN}，不得由 OBS2 绿色推定。</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@EnabledIfEnvironmentVariable(named = "D80_BOOT_RUN", matches = "true")
@DisplayName("OPS-B 真实 HTTP 观测链：requestId 贯穿、快照自反、身份盲区、无敏感串")
class OpsTraceBootTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    /** 合成身份前缀（同时是清理条件；历史行不可能命中）。 */
    private static final String OPS_PREFIX = "d80-ops-";

    /** 本轮进程内 token 明文（只存在于内存与请求头，禁落任何文件/日志断言文案）。 */
    private static String opsToken;

    @Autowired
    private TestRestTemplate http;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private com.zl.d80.logging.AccessLogProperties accessLogProperties;

    /** 合成身份每方法一循环：BeforeEach 插入 → 测试 → AfterEach 按前缀删除（幂等可重跑）。 */
    @org.junit.jupiter.api.BeforeEach
    void mintPrincipal() throws Exception {
        byte[] buf = new byte[32];
        new java.security.SecureRandom().nextBytes(buf);
        opsToken = java.util.HexFormat.of().formatHex(buf);
        String sql = "INSERT INTO two_auth_principal (token_sha256, user_id, tenant_id, dept_id,"
                + " device_scopes, role, enabled, expires_at)"
                + " VALUES (SHA2(?, 256), ?, ?, ?, CAST(? AS JSON), ?, 1, DATE_ADD(NOW(), INTERVAL 1 DAY))";
        try (Connection c = dataSource.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, opsToken);
            ps.setString(2, OPS_PREFIX + "viewer");
            ps.setString(3, "t-d80-ops");
            ps.setString(4, "d-ops");
            ps.setString(5, "[]");
            ps.setString(6, "USER");
            ps.executeUpdate();
        }
    }

    @org.junit.jupiter.api.AfterEach
    void purgeSyntheticRows() throws Exception {
        try (Connection c = dataSource.getConnection(); Statement st = c.createStatement()) {
            st.executeUpdate("DELETE FROM two_auth_principal WHERE user_id LIKE '" + OPS_PREFIX + "%'");
        }
    }

    private HttpHeaders bearer() {
        HttpHeaders h = new HttpHeaders();
        h.set("Authorization", "Bearer " + opsToken);
        return h;
    }

    @Test
    @DisplayName("OPS-B1 快照端点真链 200：定义册 15 枚且通道自证无 actuator")
    void snapshotOverRealHttp() throws Exception {
        ResponseEntity<String> resp = http.exchange("/api/v1/ops/metrics", HttpMethod.GET,
                new HttpEntity<>(bearer()), String.class);
        assertEquals(200, resp.getStatusCode().value(), "全仓 HTTP 恒 200 契约");
        JsonNode root = JSON.readTree(resp.getBody());
        JsonNode data = root.path("data");
        assertEquals(OpsMetricsController.CHANNEL_ACTUATOR, data.path("channel").asText(),
                "若为空白说明请求未达控制器（实=" + trim(resp.getBody()) + "）");
        assertEquals(17, data.path("definitions").size(),
                "口径：METRIC_DEFINITIONS 枚数经 HTTP 层原样输出（R2 增 tag_rejected=16 + D80-R1 rate_decisions=17）");
        assertTrue(data.path("meters").isArray());
        String body = resp.getBody();
        assertFalse(body.contains("jdbc:"), "快照不得含连接串");
        assertFalse(body.contains("Bearer"), "快照不得含凭据形态文本");
    }

    @Test
    @DisplayName("OPS-B2 requestId 真实链贯穿：入站头复用并回写响应头")
    void requestIdSurvivesRealChain() throws Exception {
        String header = accessLogProperties.getRequestIdHeader();
        HttpHeaders headers = bearer();
        String probe = "OPS-E2E-TRACE-1";
        headers.set(header, probe);
        ResponseEntity<String> resp = http.exchange("/api/v1/ops/metrics?prefix=d80.api",
                HttpMethod.GET, new HttpEntity<>(headers), String.class);
        assertEquals(200, resp.getStatusCode().value());
        String echoed = resp.getHeaders().getFirst(header);
        assertNotNull(echoed, "TraceIdFilter 必须回写 requestId 响应头");
        assertEquals(probe, echoed, "入站 requestId 必须被复用（贯穿判据的 HTTP 侧锚点）");
        JsonNode data = readData(resp.getBody());
        assertEquals(probe, data.path("requestId").asText(),
                "payload 自报 requestId 与响应头同值（快照行与请求同 trace 锚）");
    }

    @Test
    @DisplayName("OPS-B3 指标自反：查询动作本身被 API 环计数并出现在快照")
    void metricsEndpointCountsItself() throws Exception {
        // 先制造流量（本臂与 B1/B2 的查询均已过切面），再取 api 环快照
        http.exchange("/api/v1/ops/metrics?prefix=d80.api", HttpMethod.GET,
                new HttpEntity<>(bearer()), String.class);
        ResponseEntity<String> resp = http.exchange("/api/v1/ops/metrics?prefix=d80.api",
                HttpMethod.GET, new HttpEntity<>(bearer()), String.class);
        JsonNode meters = readData(resp.getBody()).path("meters");
        boolean selfSeen = false;
        for (JsonNode m : meters) {
            String controller = m.path("tags").path("controller").asText("");
            if (controller.startsWith("OpsMetricsController#metrics")) {
                selfSeen = true;
                assertTrue(m.path("count").asDouble(0d) >= 1d,
                        "口径：本端点被切面计数≥1（快照自反=链路闭合证据）");
            }
        }
        assertTrue(selfSeen, "真实 HTTP 请求必须进入 d80.api.calls（观测链未闭合）");
    }

    @Test
    @DisplayName("OPS-B4 真实链身份盲区：伪造身份参数被机读码显式拒绝")
    void forgedIdentityRefusedOverRealHttp() {
        ResponseEntity<String> resp = http.exchange(
                "/api/v1/ops/metrics?tenantId=t-victim", HttpMethod.GET,
                new HttpEntity<>(bearer()), String.class);
        assertEquals(200, resp.getStatusCode().value());
        assertTrue(resp.getBody().contains(OpsMetricsController.CODE_IDENTITY_FORBIDDEN),
                "身份参数拒绝必须走真链且机读码可见，实=" + trim(resp.getBody()));
    }

    /** 业务 data 节点（拒绝态 data 为空时返回 null 节点，调用方以 asText/asInt 容错）。 */
    private static JsonNode readData(String body) throws Exception {
        return JSON.readTree(body).path("data");
    }

    private static String trim(String s) {
        if (s == null) {
            return "<null>";
        }
        return s.length() > 240 ? s.substring(0, 240) + "..." : s;
    }
}
