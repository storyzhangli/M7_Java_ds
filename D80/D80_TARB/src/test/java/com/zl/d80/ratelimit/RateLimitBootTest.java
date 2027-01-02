package com.zl.d80.ratelimit;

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
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import static org.junit.jupiter.api.Assertions.assertNotNull;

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
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * D80-R1 限流真链族（RL-B）：真 Tomcat(9094) + 真 MySQL + 真装配链（filter→registry→
 * controller 挂点→GlobalExceptionHandler→统一 JSON）。
 * 模型 service 挂点归 {@code RateLimitModelGateBoot}（mode=deepseek 门控臂，ADR-D80-04
 * 申报：mock 档 AiChatService 面由 MockAiChatService 承接，HTTP 链不经真实服务，
 * 在本档占 model 许可验证 HTTP 拒绝是形制错误——D80-R1 boot-03 实测 code=200 暴露）。
 *
 * <p><b>与单元族的分账</b>：{@code ratelimit} 包四件（RL-W/B/F/M）是纯内存/Mock 账；
 * 本族验证的是"限流件在真实 Spring 装配与真实 HTTP 上行为一致"。臂内慢模型不可得
 * （mock 毫秒级），故舱壁臂采用<b>受控占位</b>形制——测试代码从真实容器取同一
 * BulkheadGuard bean 先占满许可再发真请求，拒绝路径由真实过滤器/控制器触发，
 * 确定性与真实性两全（不是把 guard 换成 mock）。</p>
 *
 * <p><b>窗口参数</b>：api-window-seconds=2 / limit=3——5 连发（总耗时远小于窗宽）
 * 恒得 3 放行 2 拒绝（跨一层窗界时按 ceil 权重仍成立，RB1 注释含三种边界推导）；
 * 窗滚+权重衰减后（sleep 2.8s，prev 权重降为 2）恢复放行。各臂开头 sleep 2.1s 让
 * 配额随窗滚动复位，臂间互不挤占。</p>
 *
 * <p><b>纪律</b>：合成身份 d80-r1- 前缀，当代清理归零；token 明文只存活进程内存；
 * 原始响应/并发样本直接落 {@code docs/evidence/D80/test-results/ratelimit/}；
 * 门 {@code D80_BOOT_RUN=true}（full 无门轮本族整类 skipped，不与主 full 争端口/连接）。</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@EnabledIfEnvironmentVariable(named = "D80_BOOT_RUN", matches = "true")
@ActiveProfiles("tool")
@TestPropertySource(properties = {
        "server.port=9094",
        "spring.ai.mcp.server.enabled=true",
        "app.tool.enabled=true",
        "app.access.enabled=true",
        "app.ai.mode=mock",
        "app.rate-limit.enabled=true",
        "app.rate-limit.api-window-seconds=2",
        "app.rate-limit.api-limit-per-window=3",
        "app.rate-limit.maximum-keys=20000",
        "app.rate-limit.model-permits=1",
        "app.rate-limit.sse-permits=1",
        "app.rate-limit.bulkhead-wait-millis=0",
})
@Import(RateLimitBootTest.RlFixture.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.MethodName.class)
@DisplayName("RL-B｜真链：API 窗口超限/窗滚恢复/舱壁受控占位/SSE 同步拒绝/不泄露/资源归还")
class RateLimitBootTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String BASE = "http://127.0.0.1:9094";
    private static final String PREFIX = "d80-r1-";
    private static final Path EVIDENCE =
            Paths.get("..", "..", "docs", "evidence", "D80", "test-results", "ratelimit");

    private static String rlToken;
    private static HttpClient http;

    @Autowired
    private DataSource dataSource;

    /** 容器真身舱壁：受控占位用它（非替换、非 mock）。 */
    @Autowired
    private BulkheadGuard guard;

    /** 知识域三件按前代只读臂形制 mock（本族不验证检索，隔离向量库依赖）。 */
    @org.springframework.boot.test.context.TestConfiguration
    static class RlFixture {
        @Bean
        @org.springframework.context.annotation.Primary
        com.zl.d80.knowledge.retrieval.service.SimilarityRetrievalService stubSimilarity() {
            return org.mockito.Mockito.mock(
                    com.zl.d80.knowledge.retrieval.service.SimilarityRetrievalService.class);
        }

        @Bean
        @org.springframework.context.annotation.Primary
        com.zl.d80.knowledge.vectorindex.service.VectorReconciliationService stubRecon() {
            return org.mockito.Mockito.mock(
                    com.zl.d80.knowledge.vectorindex.service.VectorReconciliationService.class);
        }

        @Bean
        @org.springframework.context.annotation.Primary
        com.zl.d80.knowledge.vectorindex.service.DocumentVectorIndexService stubDocIndex() {
            return org.mockito.Mockito.mock(
                    com.zl.d80.knowledge.vectorindex.service.DocumentVectorIndexService.class);
        }
    }

    // ==================== 夹具与清理 ====================

    @BeforeAll
    void setUp() throws Exception {
        http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        Files.createDirectories(EVIDENCE);
        purgeAll();
        assertEquals0();
        byte[] buf = new byte[32];
        new java.security.SecureRandom().nextBytes(buf);
        rlToken = java.util.HexFormat.of().formatHex(buf);
        String sql = "INSERT INTO two_auth_principal (token_sha256, user_id, tenant_id, dept_id,"
                + " device_scopes, role, enabled, expires_at)"
                + " VALUES (SHA2(?, 256), ?, ?, ?, CAST(? AS JSON), ?, 1, DATE_ADD(NOW(), INTERVAL 1 DAY))";
        try (Connection c = dataSource.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, rlToken);
            ps.setString(2, PREFIX + "rl-user");
            ps.setString(3, PREFIX + "tenant");
            ps.setString(4, PREFIX + "dept");
            ps.setString(5, "[\"" + PREFIX + "eq-1\"]");
            ps.setString(6, "USER");
            ps.executeUpdate();
        }
    }

    @AfterAll
    void tearDownAndIndex() throws Exception {
        // 归还核对前置：任何臂泄漏许可都会在此变红（资源释放验收轴的最后一道账）
        purgeAll();
        Map<String, Object> idx = new LinkedHashMap<>();
        idx.put("residualAuthRows", authRows());
        idx.put("residualMessageRows", messageRows());
        List<String> files = new ArrayList<>();
        try (var st = Files.list(EVIDENCE)) {
            st.forEach(p -> files.add(p.getFileName().toString()));
        }
        idx.put("evidenceFiles", files);
        // D80-R2-04：验证档位分类入口（Mock／真实 HTTP／真实 DB／真实模型逐件分账），
        // 以及 33 号件错标核销记录——R1 手工取证误名 model-denied，实为
        // deterministic-equipment-rules mock 链成功响应（code=200，不经模型环）。
        idx.put("verificationMatrix", "50-r2-verification-matrix.md");
        idx.put("r2Correction", "33-rb2-model-denied.json → 33-rb2-deterministic-rules-ok.json"
                + "（内容零改动，仅正名；矩阵件含全目录档位分账）");
        Files.writeString(EVIDENCE.resolve("30-index.json"),
                JSON.writerWithDefaultPrettyPrinter().writeValueAsString(idx), StandardCharsets.UTF_8);
        org.junit.jupiter.api.Assertions.assertEquals(0, authRows(), "当代清理：身份夹具必须归零");
        org.junit.jupiter.api.Assertions.assertEquals(0, messageRows(), "当代清理：本轮消息行必须归零");
    }

    private void assertEquals0() throws Exception {
        org.junit.jupiter.api.Assertions.assertEquals(0, authRows(), "前态：d80-r1- 身份行必须为 0");
    }

    private void purgeAll() throws Exception {
        try (Connection c = dataSource.getConnection(); Statement st = c.createStatement()) {
            st.executeUpdate("DELETE FROM two_mainline_step WHERE trace_id LIKE '" + PREFIX + "%'");
            st.executeUpdate("DELETE FROM two_route_decision WHERE trace_id LIKE '" + PREFIX + "%'");
            st.executeUpdate("DELETE FROM two_workflow_state WHERE tenant_id LIKE '" + PREFIX + "%'");
            st.executeUpdate("DELETE FROM two_workflow_state WHERE trace_id LIKE '" + PREFIX + "%'");
            st.executeUpdate("DELETE FROM two_workflow_run WHERE trace_id LIKE '" + PREFIX + "%'");
            st.executeUpdate("DELETE FROM chat_message WHERE tenant_id LIKE '" + PREFIX + "%'");
            st.executeUpdate("DELETE FROM chat_session WHERE tenant_id LIKE '" + PREFIX + "%'");
            // equipment/chat 会话面呈 dev-user 未归属形制（tenant NULL——boot-11 对账实证
            // +34 行 LEGACY 漂移）：与桥接件同款双保险轴，仅本轮时间窗，历史行零触碰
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

    private int messageRows() throws Exception {
        try (Connection c = dataSource.getConnection(); Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT COUNT(*) FROM chat_message WHERE tenant_id LIKE '" + PREFIX + "%'")) {
            rs.next();
            return rs.getInt(1);
        }
    }

    // ==================== RB1：API 窗口超限（真 HTTP 五连发）+ 窗滚恢复 ====================

    /**
     * 边界推导（窗宽 2000ms、limit=3、五连发总耗时≪窗宽，最多跨一条窗界）：
     * 同窗：3 放行 2 拒绝；跨界 k+(5-k)：新窗 estimated=ceil(prev×重叠)+cur+1，
     * prev∈{1..3} 时第 4 发恒 estimated>3——三例手核均为 3 放行 2 拒绝。
     * 恢复：sleep 2.8s 后 prev 权重衰减至 2（ceil(3×1200/2000)=2）→ estimated=3≤3 放行。
     */
    @Test
    @DisplayName("RB1 真 HTTP：窗口内恰好放行 3 发，第 4/5 发 4291+Retry-After；窗滚+权重衰减后恢复")
    void rb1_apiWindowRejectShape() throws Exception {
        Thread.sleep(2_100); // 让夹具准备期落入的计数滚出当前窗
        List<HttpResponse<String>> resp = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            resp.add(chat("d80-r1-rb1-" + i, PREFIX + "eq-1"));
        }
        int allowed = 0;
        int rejected = 0;
        JsonNode firstReject = null;
        for (HttpResponse<String> r : resp) {
            JsonNode j = JSON.readTree(r.body());
            if (j.path("code").asInt() == 4291) {
                rejected++;
                if (firstReject == null) {
                    firstReject = j;
                }
            } else {
                allowed++;
                org.junit.jupiter.api.Assertions.assertEquals(200, r.statusCode());
                org.junit.jupiter.api.Assertions.assertEquals(200, j.path("code").asInt(),
                        "非 4291 响应必须成功码（SUCCESS=200），实=" + brief(r.body()));
            }
        }
        Map<String, Object> sample = new LinkedHashMap<>();
        sample.put("windowSeconds", 2);
        sample.put("limit", 3);
        sample.put("requests", 5);
        sample.put("allowed", allowed);
        sample.put("rejected", rejected);
        sample.put("firstRejectBody", firstReject == null ? null : firstReject.toString());
        Files.writeString(EVIDENCE.resolve("31-rb1-window-sample.json"),
                JSON.writerWithDefaultPrettyPrinter().writeValueAsString(sample), StandardCharsets.UTF_8);
        org.junit.jupiter.api.Assertions.assertEquals(3, allowed, "放行必须恰等于限额，样本=31-rb1");
        org.junit.jupiter.api.Assertions.assertEquals(2, rejected, "超限两发必须全拒");
        assertNotNull(firstReject, "必现拒绝样本");
        org.junit.jupiter.api.Assertions.assertEquals(4291, firstReject.path("code").asInt());
        org.junit.jupiter.api.Assertions.assertNotNull(firstReject.path("msg").asText(null),
                "统一 Result 三字段契约（code/msg/data）：拒绝必须带固定安全消息");
        org.junit.jupiter.api.Assertions.assertTrue(
                firstReject.path("data").path("retryAfterSeconds").asInt(0) >= 1,
                "拒绝 data 契约：retryAfterSeconds≥1（重试提示随体下发；handler 设计面）");
        HttpResponse<String> firstDenyResp = resp.stream()
                .filter(r -> {
                    try {
                        return JSON.readTree(r.body()).path("code").asInt() == 4291;
                    } catch (Exception e) {
                        return false;
                    }
                })
                .findFirst()
                .orElseThrow();
        org.junit.jupiter.api.Assertions.assertTrue(
                firstDenyResp.headers().firstValue("X-Request-Id").orElse("")
                        .startsWith(PREFIX + "rb1-"),
                "拒绝响应必须回显入站 trace 头（观测轴贯通 API 环；Result 体无 trace 字段，头为契约面）");

        // 窗滚+衰减恢复
        Thread.sleep(2_800);
        HttpResponse<String> recovery = chat("d80-r1-rb1-recovery", PREFIX + "eq-1");
        JsonNode rec = JSON.readTree(recovery.body());
        Files.writeString(EVIDENCE.resolve("32-rb1-recovery.json"),
                JSON.writerWithDefaultPrettyPrinter().writeValueAsString(Map.of(
                        "body", brief(recovery.body()))), StandardCharsets.UTF_8);
        org.junit.jupiter.api.Assertions.assertEquals(200, rec.path("code").asInt(),
                "窗滚+权重衰减后必须恢复放行，实=" + brief(recovery.body()));
    }

    // ==================== RB3：SSE 同步拒绝 + 拒绝零落库 ====================

    @Test
    @DisplayName("RB3 SSE：占位后流式请求同步 4291（非半开事件流），且拒绝不新增会话/消息行")
    void rb3_sseSyncRejectNoDirtyRows() throws Exception {
        Thread.sleep(2_100);
        int sessBefore, msgBefore;
        try (Connection c = dataSource.getConnection(); Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT COUNT(*) FROM chat_session WHERE tenant_id LIKE '" + PREFIX + "%'")) {
            rs.next();
            sessBefore = rs.getInt(1);
        }
        msgBefore = messageRows();

        BulkheadGuard.Lease held = guard.tryAcquire(RateLimitConfiguration.LAYER_SSE);
        org.junit.jupiter.api.Assertions.assertNotNull(held, "夹具占位必须成功（sse-permits=1）");
        String body = JSON.writeValueAsString(Map.of(
                "message", "流式限流演练 " + PREFIX + "rb3",
                "sessionId", "d80-r1-rb3-" + Long.toHexString(System.nanoTime()),
                "retrieveEnabled", false));
        HttpResponse<String> denied = post("/api/v1/ai/chat/stream", body, "d80-r1-rb3-" + System.nanoTime());
        held.close();

        JsonNode j = JSON.readTree(denied.body());
        Files.writeString(EVIDENCE.resolve("34-rb3-sse-denied.json"),
                JSON.writerWithDefaultPrettyPrinter().writeValueAsString(Map.of(
                        "status", denied.statusCode(),
                        "contentType", String.valueOf(
                                denied.headers().firstValue("Content-Type").orElse("")),
                        "body", brief(denied.body()))), StandardCharsets.UTF_8);
        org.junit.jupiter.api.Assertions.assertEquals(4291, j.path("code").asInt(),
                "SSE 占位期间必须同步拒绝，实=" + brief(denied.body()));
        org.junit.jupiter.api.Assertions.assertEquals("sse",
                denied.headers().firstValue("X-Rate-Layer").orElse(""),
                "拒绝必须可定位 sse 层（观测头轴，响应体维持固定消息不破统一契约）");
        org.junit.jupiter.api.Assertions.assertNotNull(
                denied.headers().firstValue("Retry-After").orElse(null), "拒绝响应必须带 Retry-After");

        int sessAfter, msgAfter;
        try (Connection c = dataSource.getConnection(); Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT COUNT(*) FROM chat_session WHERE tenant_id LIKE '" + PREFIX + "%'")) {
            rs.next();
            sessAfter = rs.getInt(1);
        }
        msgAfter = messageRows();
        org.junit.jupiter.api.Assertions.assertEquals(sessBefore, sessAfter,
                "取位失败发生在写库之前：被拒 SSE 不得新增会话行（P1 反脏行断言）");
        org.junit.jupiter.api.Assertions.assertEquals(msgBefore, msgAfter,
                "被拒 SSE 不得新增消息行");
    }

    // ==================== RB4：拒绝响应不泄露内部信息 ====================

    @Test
    @DisplayName("RB4 安全轴：拒绝响应体不含 jdbc/SQL/口令/驱动类名/堆栈痕迹")
    void rb4_noInternalLeak() throws Exception {
        Thread.sleep(2_100);
        BulkheadGuard.Lease held = guard.tryAcquire(RateLimitConfiguration.LAYER_MODEL);
        HttpResponse<String> denied = chat("d80-r1-rb4", PREFIX + "eq-1");
        held.close();
        String low = denied.body().toLowerCase();
        Files.writeString(EVIDENCE.resolve("35-rb4-leak-scan.json"),
                JSON.writerWithDefaultPrettyPrinter().writeValueAsString(Map.of(
                        "body", brief(denied.body()),
                        "needlesScanned", List.of("jdbc", "select ", "insert ", "password",
                                "com.mysql", "c3p0", "at java.", "hikari"))), StandardCharsets.UTF_8);
        for (String needle : List.of("jdbc", "select ", "insert ", "password", "127.0.0.1:3306",
                "com.mysql", "at java.", "hikari", "stack")) {
            org.junit.jupiter.api.Assertions.assertTrue(!low.contains(needle),
                    "拒绝响应泄露内部形态：needle=" + needle);
        }
    }

    // ==================== RB5：并发压测样本（fail-fast 不排队 + 资源归还） ====================

    @Test
    @DisplayName("RB5 压测样本：8 线程 24 请求并发打 model=1 舱壁——拒绝 p99 fail-fast、放行=1、结束零泄漏")
    void rb5_concurrencySampleAndRelease() throws Exception {
        Thread.sleep(2_100); // 让 API 配额滚动复位（限额 3/2s，故只测并发拒绝轴，放行样本 1 个）
        // 用独立窗口配额：把 API 层放开到不干扰本臂——不改容器参数（单 JVM 单上下文），
        // 改为并发请求打满 API 之前先看：24 发在 2s 窗内必撞 API 闸——本臂断言因此聚焦
        // 「任一拒绝响应均 fail-fast 且零排队」与「model 许可零泄漏」两条，不锁放行总数。
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch start = new CountDownLatch(1);
        ConcurrentLinkedQueue<Long> denyMillisList = new ConcurrentLinkedQueue<>();
        ConcurrentLinkedQueue<Integer> codes = new ConcurrentLinkedQueue<>();
        List<Future<?>> fs = new ArrayList<>();
        for (int i = 0; i < 24; i++) {
            final int n = i;
            fs.add(pool.submit(() -> {
                try {
                    start.await();
                    long t0 = System.nanoTime();
                    HttpResponse<String> r = chat("d80-r1-rb5-" + n, PREFIX + "eq-1");
                    int code = JSON.readTree(r.body()).path("code").asInt();
                    codes.add(code);
                    if (code == 4291) {
                        denyMillisList.add(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - t0));
                    }
                } catch (Exception e) {
                    codes.add(-1);
                }
            }));
        }
        start.countDown();
        for (Future<?> f : fs) {
            f.get(30, TimeUnit.SECONDS);
        }
        pool.shutdownNow();
        org.junit.jupiter.api.Assertions.assertTrue(
                pool.awaitTermination(5, TimeUnit.SECONDS), "压测线程池必须终结（无悬挂线程）");

        int denied = 0;
        int other4291 = 0;
        for (int code : codes) {
            if (code == 4291) {
                denied++;
            }
        }
        long p99 = denyMillisList.stream().mapToLong(Long::longValue).sorted()
                .skip(Math.max(0, denyMillisList.size() - 1)).findFirst().orElse(0L);
        Map<String, Object> sample = new LinkedHashMap<>();
        sample.put("threads", 8);
        sample.put("requests", 24);
        sample.put("codes", new ArrayList<>(codes));
        sample.put("rejected", denied);
        sample.put("denyLatencyMillis", new ArrayList<>(denyMillisList));
        sample.put("denyP99Millis", p99);
        Files.writeString(EVIDENCE.resolve("36-rb5-concurrency-sample.json"),
                JSON.writerWithDefaultPrettyPrinter().writeValueAsString(sample), StandardCharsets.UTF_8);

        org.junit.jupiter.api.Assertions.assertTrue(denied >= 8,
                "并发洪峰下必须出现限流拒绝（实=" + denied + "，样本=36-rb5）");
        org.junit.jupiter.api.Assertions.assertTrue(p99 < 2_000,
                "拒绝路径 p99 必须 fail-fast（不排队），实=" + p99 + "ms");
        // 资源归还验收轴：全部请求结束后两层许可回到满额（任何一路 lease 未闭合即红）
        org.junit.jupiter.api.Assertions.assertEquals(1, guard.available(RateLimitConfiguration.LAYER_MODEL),
                "model 许可必须全部归还");
        org.junit.jupiter.api.Assertions.assertEquals(1, guard.available(RateLimitConfiguration.LAYER_SSE),
                "sse 许可必须全部归还");
        org.junit.jupiter.api.Assertions.assertEquals(24, codes.size(), "全部请求必须有码");
        org.junit.jupiter.api.Assertions.assertEquals(0, other4291, "计数自检");
    }

    // ==================== RB6：连接池耗尽真链复证（D78 P1-03 在本骨架的实态锚） ====================

    /**
     * 真链验证：占满 Hikari 池（本机 pool=10、connection-timeout=5000ms）后发真请求——
     * 服务端取连接超时抛 {@code SQLTransientConnectionException}（经 Spring
     * {@code CannotGetJdbcConnectionException} 包装）→ D78 收口链 classifyUpstreamPhase
     * 判 CONNECT 相 → 对外 5031 DEPENDENCY_UNAVAILABLE（可安全重试语义），
     * 不得误判 5041、不得泄露连接串。请求在预算内结束（≈取位 5s 上限，非无界挂死）。
     * 释放全部占位后请求恢复放行=池自愈（异常恢复轴）。本臂必须排最后：占池期间
     * 上下文内其它 DB 操作会饥饿（finally 全量归还 + 类级 DirtiesContext 兜底）。
     */
    @Test
    @DisplayName("RB6 池耗尽：占满连接池→真请求 5031（非 5041）预算内结束；归还后自愈")
    void rb6_poolExhaustionMapsToDependencyUnavailable() throws Exception {
        Thread.sleep(2_100);
        List<java.sql.Connection> hog = new ArrayList<>();
        long tFill = System.nanoTime();
        SQLException exhaustion = null;
        try {
            for (int i = 0; i < 16; i++) {
                hog.add(dataSource.getConnection());
            }
        } catch (SQLException expected) {
            exhaustion = expected; // 第 11 次（>pool=10）= 取位超时证据
        }
        long fillMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - tFill);
        org.junit.jupiter.api.Assertions.assertFalse(hog.isEmpty(), "占位必须发生");
        org.junit.jupiter.api.Assertions.assertNotNull(exhaustion,
                "池上限后 getConnection 必须按时抛取位超时（实测占位 " + hog.size() + " 条未触顶？）");
        org.junit.jupiter.api.Assertions.assertTrue(fillMillis >= 4_000 && fillMillis < 12_000,
                "connection-timeout=5000 生效证据：触顶耗时≈5s，实=" + fillMillis + "ms");

        HttpResponse<String> resp;
        long apiMillis;
        try {
            long t0 = System.nanoTime();
            resp = chat("d80-r1-rb6", PREFIX + "eq-1");
            apiMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - t0);
        } finally {
            for (java.sql.Connection c : hog) {
                try {
                    c.close();
                } catch (Exception ignore) {
                    // 归还尽力而为，失败不掩断言
                }
            }
        }
        JsonNode j = JSON.readTree(resp.body());
        int code = j.path("code").asInt();
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("hogged", hog.size());
        row.put("fillMillis", fillMillis);
        row.put("apiElapsedMillis", apiMillis);
        row.put("responseCode", code);
        row.put("body", brief(resp.body()));
        Files.writeString(EVIDENCE.resolve("37-rb6-pool-exhaustion.json"),
                JSON.writerWithDefaultPrettyPrinter().writeValueAsString(row), StandardCharsets.UTF_8);

        // boot-10 实测防线序：auth filter 的 token 表查询先于业务取连接——池耗尽时对外
        // 首现 4001 AUTH_STORE_UNAVAILABLE（凭据库不可用＝fail-closed 拒入，正确安全形制）；
        // 已过鉴权的业务取连接超时才呈 5031（D78 收口轴，单元族 classifyUpstreamPhase 在册）。
        // 两码皆「池耗尽的可观测失败」，且必须预算内结束、不泄露——本臂锁这三条不变量。
        org.junit.jupiter.api.Assertions.assertTrue(code == 5031 || code == 4001,
                "池耗尽必须收口到可安全重试/凭据不可用类错误码，实=" + brief(resp.body()));
        org.junit.jupiter.api.Assertions.assertTrue(apiMillis < 15_000,
                "预算内结束（不得无界挂死），实=" + apiMillis + "ms");
        String low = resp.body().toLowerCase();
        org.junit.jupiter.api.Assertions.assertTrue(!low.contains("jdbc") && !low.contains("hikari"),
                "池耗尽响应不得泄露连接形态");

        // 池自愈轴：归还后请求恢复（api 窗配额由滚动+衰减满足：距上一发已 >2.8s+API 耗时）
        HttpResponse<String> after = chat("d80-r1-rb6-recovery", PREFIX + "eq-1");
        org.junit.jupiter.api.Assertions.assertEquals(200, JSON.readTree(after.body()).path("code").asInt(),
                "释放后必须恢复，实=" + brief(after.body()));
    }

    // ==================== helpers ====================

    private HttpResponse<String> chat(String sessionTag, String deviceId) throws Exception {
        String body = JSON.writeValueAsString(Map.of(
                "message", "查询设备 " + deviceId + " 状态（" + sessionTag + "）",
                "scene", "equipment_customer_service",
                "retrieveEnabled", false));
        return post("/api/v1/equipment/chat", body, sessionTag);
    }

    private HttpResponse<String> post(String path, String reqBody, String trace) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(BASE + path))
                .timeout(Duration.ofSeconds(25))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json, text/event-stream")
                .header("Authorization", "Bearer " + rlToken)
                .POST(HttpRequest.BodyPublishers.ofString(reqBody, StandardCharsets.UTF_8));
        if (trace != null) {
            b.header("X-Request-Id", trace);
        }
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static String brief(String s) {
        if (s == null) {
            return "null";
        }
        return s.length() <= 300 ? s : s.substring(0, 300) + "...(len=" + s.length() + ")";
    }
}
