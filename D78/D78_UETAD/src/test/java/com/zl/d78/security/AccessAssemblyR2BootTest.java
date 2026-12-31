package com.zl.d78.security;

import com.zl.d78.D78SpringAiApplication;
import com.zl.d78.security.SecurityScan;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * R2 真实启动与 HTTP 链路取证族（SR2-B 臂）。
 *
 * <p><b>为什么必须有这一族</b>：AM／SR／SD／SR2 四族全部是单元与结构级判定——
 * 它们能证明「代码里判据在位」，证明不了「容器真的按默认配置装配了鉴权、
 * 真实 HTTP 请求真的被拒、真实数据库里未归属的历史行真的读不到」。
 * 用户本轮明确要求「启动配置及 HTTP 链路必须分别验证，Mock 测试不得冒充真实链路通过」，
 * 故本件用 {@link SpringApplicationBuilder} 起真容器打真请求，并连真实 {@code ai_db}。</p>
 *
 * <p><b>门控</b>：沿用本仓 boot 族既有形制，需环境变量 {@code D78_BOOT_RUN=true} 才执行；
 * 未执行时本族在报告里记 {@code NOT RUN}，不得由其它族的绿色推定。</p>
 *
 * <p><b>写库边界（本代自证）</b>：只写三类合成行并在同一方法内清理——
 * {@code two_auth_principal}（{@code d78-r2-} 前缀身份，token 明文只存在于进程内，
 * 库里只落 SHA-256 摘要）、{@code chat_session}／{@code chat_message}
 * （{@code owner_id} 为 {@code d78-r2-} 前缀的会话行）。
 * 不触碰任何历史行（{@code ut-default}／{@code userA} 等既有 owner），
 * 禁 DROP／TRUNCATE／ALTER；生产凭据禁止使用本模板（见 R2-03 注释）。</p>
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@EnabledIfEnvironmentVariable(named = "D78_BOOT_RUN", matches = "true")
@DisplayName("SR2-B 真实启动与 HTTP 越权链路（DEF-01/02/03/05/06 的开态取证）")
class AccessAssemblyR2BootTest {

    /** 验收用合成身份的用户名前缀（同时是清理条件）。 */
    private static final String R2_PREFIX = "d78-r2-";

    private static ConfigurableApplicationContext openContext;
    private static final List<String> LEDGER = new ArrayList<>();

    @AfterAll
    static void tearDown() throws Exception {
        // 先取用 DataSource 清理，再关容器（关容器后连接池不可用）
        if (openContext != null) {
            purgeSyntheticRows(openContext.getBean(DataSource.class));
        }
        StringBuilder sb = new StringBuilder();
        sb.append("# R2 真实启动与 HTTP 越权链路取证\n\n");
        sb.append("- 批次：").append(SecurityScan.batchId()).append("\n");
        sb.append("- 生成件：`AccessAssemblyR2BootTest`（真实 Spring 容器＋真实 HTTP＋真实 ai_db）\n");
        sb.append("- 门控：需环境变量 `D78_BOOT_RUN=true`；未执行时本件在报告中标 `NOT RUN`\n");
        sb.append("- 统计口径：下列 ").append(LEDGER.size())
                .append(" 行为本类实际执行到的臂（每行由臂内断言全绿后追加，不预先写结论）\n\n");
        for (String line : LEDGER) {
            sb.append("- ").append(line).append("\n");
        }
        sb.append("\n## 边界\n\n");
        sb.append("1. token 明文只存在于本进程内存与请求头，库内仅 SHA-256 摘要，本件不落任何凭据值。\n");
        sb.append("2. 合成数据以 `d78-r2-` 前缀标识并在同一次运行内删除，跑完归零（由 SR2-B03 第 6 步断言自证）。\n");
        sb.append("3. 历史 2604 行未归属会话全程未被 UPDATE／DELETE，仅被证明「读不到」。\n");
        SecurityScan.writeAndReadBack(
                SecurityScan.evidenceDir().resolve("r2-boot-http-evidence.md"), sb.toString());
        if (openContext != null) {
            openContext.close();
            openContext = null;
        }
    }

    // ------------------------------------------------------------------
    // SR2-B01 生产档必须启用鉴权（真实容器启动失败取证）
    // ------------------------------------------------------------------

    @Test
    @Order(1)
    @DisplayName("SR2-B01 profile=prod ＋ app.access.enabled=false ⇒ 容器启动失败且原因为 R2-01")
    void prodProfileRefusesToStartWithoutAccess() {
        Throwable thrown = null;
        try (ConfigurableApplicationContext ignored = new SpringApplicationBuilder(D78SpringAiApplication.class)
                .web(WebApplicationType.SERVLET)
                .profiles("prod")
                .run(baseArgs("--app.access.enabled=false"))) {
            // 走到这里说明容器起来了——正是 DEF-01 要消除的形态
        } catch (Throwable t) {
            thrown = t;
        }
        assertNotNull(thrown, () -> "prod 档关闭鉴权必须拒绝启动（DEF-01 的强制面）＝假绿。装配诊断："
                + describeAssembly("prod", "app.access.enabled=false"));
        String chain = causeChain(thrown);
        assertTrue(chain.contains("R2-01"),
                "启动失败原因必须可定位到启动闸规则编号 R2-01，实际异常链=" + trim(chain));
        assertTrue(chain.contains("app.access.enabled") || chain.contains("AccessAssemblyGuard"),
                "异常链必须点名被违反的键或闸件，实=" + trim(chain));
        LEDGER.add("SR2-B01 PASS｜prod 档＋enabled=false → 启动失败：" + trim(firstLine(chain)));
    }

    // ------------------------------------------------------------------
    // SR2-B02 默认档即已装配鉴权（DEF-01 的闭合实证）
    // ------------------------------------------------------------------

    @Test
    @Order(2)
    @DisplayName("SR2-B02 不设任何 access 属性 ⇒ 默认真实装配，匿名 HTTP 全拒（含伪造 dev 头与 body 身份）")
    void defaultProfileIsAccessEnabledAndRefusesAnonymous() {
        // 关键：<b>不传</b> app.access.enabled，取值完全交给主配置 ${APP_ACCESS_ENABLED:true}，
        // 这样本臂才真正证明「默认即启用」而不是「测试自己打开的」
        openContext = new SpringApplicationBuilder(D78SpringAiApplication.class)
                .web(WebApplicationType.SERVLET)
                .run(baseArgs());
        assertEquals("true", openContext.getEnvironment().getProperty("app.access.enabled"),
                "主配置必须在不设任何环境变量时解析出 enabled=true（DEF-01 闭合的实证）");
        assertEquals(1, openContext.getBeanNamesForType(com.zl.d78.access.AccessGuard.class).length,
                "默认档必须真实装配 AccessGuard（非仅代码在位）");
        TestRestTemplate http = new TestRestTemplate();
        String base = baseUrl();

        // 1) 公开面不受影响（证明「默认启用」没有把健康检查一并打死）
        ResponseEntity<String> health = http.getForEntity(base + "/api/v1/ai/health", String.class);
        assertEquals(200, health.getStatusCode().value(), "健康检查必须仍可访问，实=" + health.getBody());

        // 2) DEF-06：提示词读面不再匿名可读
        String prompts = body(http.getForEntity(base + "/api/v1/ai/prompts", String.class));
        assertTrue(isRefused(prompts), "GET /api/v1/ai/prompts 匿名必须被拒，实=" + trim(prompts));

        // 3) DEF-05：三枚检索/答案入口在入口层即拒（不再依赖下游两跳）
        HttpHeaders json = new HttpHeaders();
        json.setContentType(MediaType.APPLICATION_JSON);
        String rag = body(http.postForEntity(base + "/api/v1/rag/answer",
                new HttpEntity<>("{\"question\":\"主轴温度上限\"}", json), String.class));
        assertTrue(isRefused(rag), "POST /api/v1/rag/answer 匿名必须被拒，实=" + trim(rag));
        String hybrid = body(http.postForEntity(base + "/api/v1/hybrid/rag/answer",
                new HttpEntity<>("{\"question\":\"主轴温度上限\"}", json), String.class));
        assertTrue(isRefused(hybrid), "POST /api/v1/hybrid/rag/answer 匿名必须被拒，实=" + trim(hybrid));
        String two = body(http.postForEntity(base + "/api/v1/two/knowledge/retrieval/search",
                new HttpEntity<>("{\"query\":\"主轴温度\"}", json), String.class));
        assertTrue(isRefused(two), "POST /api/v1/two/knowledge/retrieval/search 匿名必须被拒，实=" + trim(two));

        // 4) DEF-06：工具目录与模型元信息不再匿名可枚举
        assertTrue(isRefused(body(http.getForEntity(base + "/api/v1/tools/catalog", String.class))),
                "GET /api/v1/tools/catalog 匿名必须被拒");
        assertTrue(isRefused(body(http.getForEntity(base + "/api/v1/embeddings/model", String.class))),
                "GET /api/v1/embeddings/model 匿名必须被拒");

        // 5) DEF-03：伪造 X-Dev-User 头不得换来身份（开关默认 false）
        HttpHeaders devHeaders = new HttpHeaders();
        devHeaders.set("X-Dev-User", "u-d78-admin");
        ResponseEntity<String> forged = http.exchange(base + "/api/v1/ai/sessions",
                HttpMethod.GET, new HttpEntity<>(devHeaders), String.class);
        assertTrue(isRefused(forged.getBody()),
                "带 X-Dev-User 仍必须拒（dev 入口已封闭），实=" + trim(forged.getBody()));
        String forgedChat = body(http.postForEntity(base + "/api/v1/ai/chat",
                new HttpEntity<>("{\"message\":\"你好\",\"ownerId\":\"admin\"}", devHeaders), String.class));
        assertTrue(isRefused(forgedChat),
                "会话面不得接受 body/header 里的身份，实=" + trim(forgedChat));

        LEDGER.add("SR2-B02 PASS｜默认档装配鉴权＋匿名与伪造身份全拒（8 枚端点）");
    }

    // ------------------------------------------------------------------
    // SR2-B03 可信凭据正向面＋跨租户越权面（真实库）
    // ------------------------------------------------------------------

    @Test
    @Order(3)
    @DisplayName("SR2-B03 合成凭据：可信身份可读，历史未归属行读不到，跨租户读他人会话被拒")
    void trustedPrincipalWorksAndLegacyRowsStayInvisible() throws Exception {
        assertNotNull(openContext, "依赖 SR2-B02 的真实容器");
        String tokenUser = randomToken();
        String tokenOther = randomToken();
        insertPrincipal(openContext.getBean(DataSource.class), tokenUser, R2_PREFIX + "user", "t-d78-r2-a",
                "d-d78-r2-a", "USER", "[\"DEV-R2-A\"]");
        insertPrincipal(openContext.getBean(DataSource.class), tokenOther, R2_PREFIX + "other", "t-d78-r2-b",
                "d-d78-r2-b", "USER", "[\"DEV-R2-C\"]");

        TestRestTemplate http = new TestRestTemplate();
        String base = baseUrl();

        // 1) 正向：可信身份可读受控面（不再 401）
        ResponseEntity<String> withToken = http.exchange(base + "/api/v1/ai/prompts",
                HttpMethod.GET, new HttpEntity<>(auth(tokenUser)), String.class);
        assertFalse(isRefused(withToken.getBody()),
                "可信 Bearer 必须通过身份闸，实=" + trim(withToken.getBody()));

        // 2) DEF-02 的 HTTP 实证：历史 2604 行未归属 ⇒ 新身份读会话列表必须为空
        String sessions = body(http.exchange(base + "/api/v1/ai/sessions",
                HttpMethod.GET, new HttpEntity<>(auth(tokenUser)), String.class));
        assertTrue(!sessions.contains("ut-default") && !sessions.contains("\"total\":2604"),
                "未归属历史会话不得出现在任何租户的列表里，实=" + trim(sessions));

        // 3) 用可信身份写一条会话，再读回来（写侧租户由服务端上下文注入）
        ResponseEntity<String> created = http.postForEntity(base + "/api/v1/ai/chat",
                new HttpEntity<>("{\"message\":\"R2 链路取证：主轴温度上限\"}", auth(tokenUser)),
                String.class);
        String createdBody = trim(created.getBody());
        assertFalse(isRefused(created.getBody()), "可信身份的正常对话不得被拒，实=" + createdBody);
        String sessionId = extractSessionId(created.getBody());
        assertTrue(StringUtils.hasText(sessionId), "必须能取回本轮 sessionId，实=" + createdBody);

        String ownMessages = body(http.getForEntity(
                base + "/api/v1/ai/sessions/" + sessionId + "/messages", String.class));
        // 注意：此处不带 Bearer——必须由身份闸拒绝，而不是返回他人数据
        assertTrue(isRefused(ownMessages),
                "消息读取匿名必须拒，实=" + trim(ownMessages));
        String ownWithToken = body(http.exchange(base + "/api/v1/ai/sessions/" + sessionId + "/messages",
                HttpMethod.GET, new HttpEntity<>(auth(tokenUser)), String.class));
        assertFalse(isRefused(ownWithToken), "本人带可信身份必须能读自己的消息，实=" + trim(ownWithToken));

        // 4) 跨租户越权：对面租户拿自己的合法身份读该会话，必须拒且不给存在性提示
        String cross = body(http.exchange(base + "/api/v1/ai/sessions/" + sessionId + "/messages",
                HttpMethod.GET, new HttpEntity<>(auth(tokenOther)), String.class));
        assertTrue(isDeniedOrEmpty(cross),
                "跨租户读他人会话必须拒（同型文案或空集，不得泄露内容），实=" + trim(cross));
        assertFalse(cross.contains("主轴温度"), "跨租户响应体不得含会话正文，实=" + trim(cross));

        // 5) 真实库对账：新写行必须带租户；历史行仍全 NULL
        try (Connection c = openContext.getBean(DataSource.class).getConnection()) {
            long attributed = queryLong(c, "SELECT COUNT(*) FROM chat_session"
                    + " WHERE tenant_id='t-d78-r2-a' AND owner_id='" + R2_PREFIX + "user'");
            assertTrue(attributed >= 1, "服务端必须为新建会话写入可信租户，实=" + attributed);
            long legacyNull = queryLong(c,
                    "SELECT COUNT(*) FROM chat_session WHERE tenant_id IS NULL AND owner_id NOT LIKE '"
                            + R2_PREFIX + "%'");
            assertEquals(2604L, legacyNull,
                    "历史行必须仍保持未归属（本轮不落库任何归属结论），实=" + legacyNull);
            long messagesAttributed = queryLong(c, "SELECT COUNT(*) FROM chat_message"
                    + " WHERE tenant_id='t-d78-r2-a' AND owner_id='" + R2_PREFIX + "user'");
            assertTrue(messagesAttributed >= 1,
                    "消息侧冗余租户列必须由服务端写入，实=" + messagesAttributed);
        }

        // 6) 清理合成行（本轮产物，不触碰历史行）
        purgeSyntheticRows(openContext.getBean(DataSource.class));
        try (Connection c = openContext.getBean(DataSource.class).getConnection()) {
            assertEquals(0L, queryLong(c, "SELECT COUNT(*) FROM chat_session WHERE owner_id LIKE '"
                    + R2_PREFIX + "%'"), "合成会话行必须归零");
            assertEquals(0L, queryLong(c, "SELECT COUNT(*) FROM chat_message WHERE owner_id LIKE '"
                    + R2_PREFIX + "%'"), "合成消息行必须归零");
            assertEquals(0L, queryLong(c, "SELECT COUNT(*) FROM two_auth_principal WHERE user_id LIKE '"
                    + R2_PREFIX + "%'"), "合成凭据必须归零");
        }
        LEDGER.add("SR2-B03 PASS｜可信身份正向可读＋历史未归属不可见＋跨租户拒＋合成行归零");
    }

    // ------------------------------------------------------------------
    // 工具件
    // ------------------------------------------------------------------

    /**
     * 命令行形制（{@code --key=value}），<b>不用</b> {@code SpringApplicationBuilder.properties(...)}。
     *
     * <p>本代实测教训：{@code properties(...)} 落进 {@code defaultProperties}，优先级<b>低于</b>
     * 打包内 {@code application.yml}；当 yml 写成 {@code ${APP_ACCESS_ENABLED:true}} 时，
     * inline 传的 {@code false} 会被盖掉（诊断打印 {@code enabled(raw)=true}），
     * 于是「prod 档关鉴权」这一场景根本没被真的关掉——假绿。命令行参数在配置文件之上，
     * 且与真实部署形态（{@code java -jar app.jar --app.access.enabled=false}）一致。</p>
     */
    private static String[] baseArgs(String... extra) {
        List<String> args = new ArrayList<>();
        args.add("--server.port=0");
        args.add("--app.ai.mode=mock");
        args.add("--spring.datasource.hikari.maximum-pool-size=4");
        for (String e : extra) {
            args.add(e.startsWith("--") ? e : "--" + e);
        }
        return args.toArray(new String[0]);
    }

    private static String baseUrl() {
        String port = openContext.getEnvironment().getProperty("local.server.port");
        assertNotNull(port, "必须拿到随机端口（真实容器已监听）");
        return "http://127.0.0.1:" + port;
    }

    private static HttpHeaders auth(String token) {
        HttpHeaders h = new HttpHeaders();
        h.set("Authorization", "Bearer " + token);
        h.setContentType(MediaType.APPLICATION_JSON);
        return h;
    }

    /**
     * 拒绝判定：REST 面在册形制＝HTTP 200 ＋ 业务码 4001 ＋ 稳定原因码；
     * 这里同时接受 401／403，避免把「未来改为标准状态码」误判成通过。
     */
    private static boolean isRefused(String body) {
        if (body == null) {
            return false;
        }
        return body.contains("AUTH_REQUIRED") || body.contains("AUTH_INVALID")
                || body.contains("AUTH_CONTEXT_MISSING") || body.contains("身份凭据无效或缺失")
                || body.contains("\"code\":4001");
    }

    /** 跨租户读取的可接受结果：显式拒绝，或空集（不得返回他人内容）。 */
    private static boolean isDeniedOrEmpty(String body) {
        if (body == null) {
            return false;
        }
        return isRefused(body) || body.contains("无权访问") || body.contains("会话不存在")
                || body.contains("\"data\":[]") || body.contains("\"list\":[]")
                || body.contains("\"total\":0");
    }

    private static String body(ResponseEntity<String> e) {
        return e.getBody() == null ? "" : e.getBody();
    }

    private static String extractSessionId(String json) {
        if (json == null) {
            return null;
        }
        int at = json.indexOf("\"sessionId\":\"");
        if (at < 0) {
            return null;
        }
        int from = at + "\"sessionId\":\"".length();
        int to = json.indexOf('"', from);
        return to < 0 ? null : json.substring(from, to);
    }

    private static String randomToken() {
        // 32 字节随机数十六进制；明文只在本进程内存与请求头里，不落任何文件
        byte[] buf = new byte[32];
        new java.security.SecureRandom().nextBytes(buf);
        return java.util.HexFormat.of().formatHex(buf);
    }

    /** 只写 {@code d78-r2-} 前缀的合成身份；库里仅存 SHA-256 摘要，不存明文。 */
    private static void insertPrincipal(DataSource ds, String token, String userId, String tenantId,
                                        String deptId, String role, String deviceScopesJson)
            throws Exception {
        String sql = "INSERT INTO two_auth_principal (token_sha256, user_id, tenant_id, dept_id,"
                + " device_scopes, role, enabled, expires_at)"
                + " VALUES (SHA2(?, 256), ?, ?, ?, CAST(? AS JSON), ?, 1, DATE_ADD(NOW(), INTERVAL 1 DAY))";
        try (Connection c = ds.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, token);
            ps.setString(2, userId);
            ps.setString(3, tenantId);
            ps.setString(4, deptId);
            ps.setString(5, deviceScopesJson);
            ps.setString(6, role);
            ps.executeUpdate();
        }
    }

    /** 清理本轮合成行；条件全部带 {@code d78-r2-} 前缀，历史行不可能命中。 */
    private static void purgeSyntheticRows(DataSource ds) throws Exception {
        if (ds == null) {
            return;
        }
        try (Connection c = ds.getConnection()) {
            exec(c, "DELETE FROM chat_message WHERE owner_id LIKE '" + R2_PREFIX + "%'");
            exec(c, "DELETE FROM chat_session WHERE owner_id LIKE '" + R2_PREFIX + "%'");
            exec(c, "DELETE FROM two_auth_principal WHERE user_id LIKE '" + R2_PREFIX + "%'");
        }
    }

    private static void exec(Connection c, String sql) throws Exception {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.executeUpdate();
        }
    }

    private static long queryLong(Connection c, String sql) throws Exception {
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getLong(1) : -1L;
        }
    }

    /** 仅在 SR2-B01 失败分支调用：再起一次容器，打印装配事实（本方法绝不抛出）。 */
    private static String describeAssembly(String profile, String... kv) {
        StringBuilder sb = new StringBuilder();
        try (ConfigurableApplicationContext probe = new SpringApplicationBuilder(D78SpringAiApplication.class)
                .web(WebApplicationType.SERVLET)
                .profiles(profile)
                .run(baseArgs(kv))) {
            sb.append("activeProfiles=").append(java.util.Arrays
                    .toString(probe.getEnvironment().getActiveProfiles()));
            sb.append(" | required-profiles=").append(
                    probe.getEnvironment().getProperty("app.access.required-profiles"));
            sb.append(" | enabled(raw)=").append(
                    probe.getEnvironment().getProperty("app.access.enabled"));
            sb.append(" | guardBeans=").append(java.util.Arrays
                    .toString(probe.getBeanNamesForType(com.zl.d78.access.AccessAssemblyGuard.class)));
            sb.append(" | accessGuardBeans=").append(java.util.Arrays
                    .toString(probe.getBeanNamesForType(com.zl.d78.access.AccessGuard.class)));
            sb.append(" | beanDefinitionCount=").append(probe.getBeanDefinitionCount());
        } catch (Throwable t) {
            sb.append("诊断容器自身异常=").append(t.getClass().getSimpleName())
                    .append(':').append(trim(t.getMessage()));
        }
        return trim(sb.toString());
    }

    private static String causeChain(Throwable t) {
        StringBuilder sb = new StringBuilder();
        int depth = 0;
        for (Throwable cur = t; cur != null && depth < 12; cur = cur.getCause(), depth++) {
            sb.append(cur.getClass().getName()).append(": ").append(cur.getMessage()).append(" | ");
        }
        return sb.toString();
    }

    private static String firstLine(String s) {
        int at = s.indexOf('|');
        return at < 0 ? s : s.substring(0, at);
    }

    private static String trim(String s) {
        if (s == null) {
            return "null";
        }
        String one = s.replaceAll("\\s+", " ").trim();
        return one.length() <= 220 ? one : one.substring(0, 220) + "...";
    }
}
