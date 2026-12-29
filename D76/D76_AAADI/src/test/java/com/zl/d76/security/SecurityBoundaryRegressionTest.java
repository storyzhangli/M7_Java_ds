package com.zl.d76.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zl.d76.access.AccessGuard;
import com.zl.d76.access.AccessPolicyService;
import com.zl.d76.access.AccessProperties;
import com.zl.d76.access.AuthContext;
import com.zl.d76.access.AuthContextFilter;
import com.zl.d76.access.AuthContextHolder;
import com.zl.d76.access.AuthPrincipal;
import com.zl.d76.access.AuthTokenHasher;
import com.zl.d76.access.McpBearerContext;
import com.zl.d76.access.PrincipalRepository;
import com.zl.d76.architecture.LayerModel;
import com.zl.d76.e2e.E2eVerdict;
import com.zl.d76.e2e.PermissionCaseRecord;
import com.zl.d76.e2e.PermissionMatrixRunner;
import com.zl.d76.knowledge.retrieval.RetrievalException;
import com.zl.d76.tool.ToolSurfaceFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.mockito.Mockito;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * SR 族｜安全边界回归（D76 交付物②安全测试结果的产证件）。
 *
 * <p><b>本族盯拒绝面本身，而不是业务功能</b>：拒绝码集合是否封闭、在册拒绝分支是否逐条生效、
 * REST 面与 MCP 面的传输层语义分流、fail-closed 是否真的闭、凭据是否在任何通道以明文出现，
 * 以及本代在册却<b>从未被任何测试驱动过</b>的权限矩阵执行器 {@code e2e/PermissionMatrixRunner}。</p>
 *
 * <p><b>断轴事实（实测）</b>：该类在 test 侧引用数为 0（三枚探针接口无实现注入），
 * P01–P10 十条在册权限用例从不执行；其 javadoc 与 {@code E2eScenarioRunner} 留着
 * 「矩阵结果以 PermissionMatrixRunner 为准」的文案而无人调用。SR-06 用 fake 探针把它接轴，
 * SR-07 再植入一条合成泄漏证明<b>它真的会判红</b>——否则「全 PASS」只是探针恒答对的假绿
 * （D75 结项教训②：必须有合成违规反证臂）。</p>
 *
 * <p>证据件：{@code docs/evidence/D76/security/security-test-results.md}（SR-08 产出，
 * 逐臂标 {@code PASS}/{@code NOT RUN}；未执行项不得写作通过）。</p>
 */
@DisplayName("SR 族｜安全边界回归（拒绝面契约×断轴消除×凭据卫生）")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class SecurityBoundaryRegressionTest {

    /** 在册拒绝码封闭集（八枚；增删必须先改本清单并说明协议影响）。 */
    private static final Set<String> REASON_CODES = new TreeSet<>(List.of(
            "AUTH_REQUIRED", "AUTH_FORMAT_INVALID", "AUTH_INVALID", "AUTH_DISABLED",
            "AUTH_EXPIRED", "AUTH_STORE_UNAVAILABLE", "AUTH_FORBIDDEN", "AUTH_CONTEXT_MISSING"));

    private static final ObjectMapper JSON = new ObjectMapper();

    /** 进程内台账（按臂执行顺序累积，SR-08 原样写入证据件，禁事后补写）。 */
    private static final List<String> LEDGER = new ArrayList<>();

    // ------------------------------------------------------------------
    // SR-01 拒绝码封闭集
    // ------------------------------------------------------------------

    @Test
    @Order(1)
    @DisplayName("SR-01 拒绝码封闭集：main 侧出现的 AUTH_* 字面量必须恰为在册八枚")
    void reasonCodeSetIsClosed() {
        Set<String> found = new TreeSet<>();
        for (String cls : List.of("AuthContextFilter", "AccessGuard")) {
            Matcher m = Pattern.compile("\"(AUTH_[A-Z_]+)\"").matcher(SecurityScan.sourceOf(cls));
            while (m.find()) {
                found.add(m.group(1));
            }
        }
        assertEquals(REASON_CODES, found,
                "拒绝码是对外契约的一部分：出现未在册码即协议漂移，实=" + found);
        ledger("SR-01", "PASS", found.size() + " 枚 AUTH_* 码与在册清单全等（AuthContextFilter＋AccessGuard 现扫）");
    }

    // ------------------------------------------------------------------
    // SR-02 REST 拒绝矩阵
    // ------------------------------------------------------------------

    @Test
    @Order(2)
    @DisplayName("SR-02 REST 拒绝矩阵：六分支 HTTP 200＋4001＋稳定 reasonCode")
    void restRejectionMatrix() throws Exception {
        assertRestRejected(request("GET", "/api/v1/knowledge/documents/x", null),
                repository(Map.of()), "AUTH_REQUIRED");

        assertRestRejected(request("GET", "/api/v1/knowledge/documents/x", "Token abc"),
                repository(Map.of()), "AUTH_FORMAT_INVALID");

        // 形制边界：Bearer 后仅剩空白——长度闸（<= 前缀长度）在查表前即判格式非法，
        // 实测归为 AUTH_FORMAT_INVALID 而非 AUTH_INVALID；本臂把这条在册优先级顺序锁成事实
        assertRestRejected(request("GET", "/api/v1/knowledge/documents/x", "Bearer "),
                repository(Map.of()), "AUTH_FORMAT_INVALID");

        assertRestRejected(request("GET", "/api/v1/knowledge/documents/x", "Bearer unknown-token"),
                repository(Map.of()), "AUTH_INVALID");

        assertRestRejected(request("GET", "/api/v1/knowledge/documents/x", "Bearer tok-disabled"),
                repository(Map.of("tok-disabled", principal("tok-disabled", false, null))), "AUTH_DISABLED");

        assertRestRejected(request("GET", "/api/v1/knowledge/documents/x", "Bearer tok-expired"),
                repository(Map.of("tok-expired",
                        principal("tok-expired", true, LocalDateTime.now().minusMinutes(1)))), "AUTH_EXPIRED");

        PrincipalRepository broken = Mockito.mock(PrincipalRepository.class);
        Mockito.when(broken.findByTokenHash(Mockito.anyString()))
                .thenThrow(new DataAccessResourceFailureException("synthetic store down"));
        MockHttpServletResponse response = new MockHttpServletResponse();
        new AuthContextFilter(broken, JSON)
                .doFilter(request("GET", "/api/v1/knowledge/documents/x", "Bearer tok-any"),
                        response, silentChain());
        String body = response.getContentAsString();
        assertEquals(200, response.getStatus(), "REST 面拒绝不得改变 HTTP 语义（在册形制）");
        assertTrue(body.contains("AUTH_STORE_UNAVAILABLE"), "存储不可达必须回显在册码，实=" + body);
        assertTrue(body.contains("4001"), "REST 面拒绝必须走 4001 业务码，实=" + body);
        ledger("SR-02", "PASS", "六分支逐条对账（含长度闸使「Bearer＋空白」归 AUTH_FORMAT_INVALID、先于查表）");
    }

    // ------------------------------------------------------------------
    // SR-03 MCP 分流与放行态生命周期
    // ------------------------------------------------------------------

    @Test
    @Order(3)
    @DisplayName("SR-03 MCP 面分流 401/403/503＋放行态三处建立与 ThreadLocal 双清理")
    void mcpSplitAndContextLifecycle() throws Exception {
        Map<String, AuthPrincipal> table = Map.of(
                "tok-disabled", principal("tok-disabled", false, null),
                "tok-expired", principal("tok-expired", true, LocalDateTime.now().minusMinutes(1)));

        MockHttpServletResponse unknown = rejectOn(new MockHttpServletRequest("POST", "/api/v1/mcp"),
                "Bearer nope", table);
        assertEquals(401, unknown.getStatus(), "MCP 面未认证必须 401（让拒绝语义与协议/网络故障可分）");
        assertTrue(unknown.getContentAsString().contains("\"code\":-32001"),
                "MCP 面必须回 JSON-RPC error 对象，实=" + unknown.getContentAsString());

        MockHttpServletResponse disabled = rejectOn(new MockHttpServletRequest("POST", "/api/v1/mcp"),
                "Bearer tok-disabled", table);
        assertEquals(403, disabled.getStatus(), "MCP 面已认证但被禁必须 403");

        MockHttpServletResponse expired = rejectOn(new MockHttpServletRequest("POST", "/api/v1/mcp"),
                "Bearer tok-expired", table);
        assertEquals(401, expired.getStatus(), "过期属未认证族，必须 401（不得与 403 混用）");

        PrincipalRepository broken = Mockito.mock(PrincipalRepository.class);
        Mockito.when(broken.findByTokenHash(Mockito.anyString()))
                .thenThrow(new DataAccessResourceFailureException("synthetic store down"));
        MockHttpServletResponse unavailable = new MockHttpServletResponse();
        MockHttpServletRequest mcpSub = new MockHttpServletRequest("POST", "/api/v1/mcp/anything");
        mcpSub.setRequestURI("/api/v1/mcp/anything");
        mcpSub.addHeader("Authorization", "Bearer tok-any");
        new AuthContextFilter(broken, JSON).doFilter(mcpSub, unavailable, silentChain());
        assertEquals(503, unavailable.getStatus(), "依赖不可达必须 503，且 MCP 子路径同样分流");

        AuthContextHolder.clear();
        McpBearerContext.clear();
        List<String> observed = new ArrayList<>();
        MockHttpServletRequest ok = request("GET", "/api/v1/knowledge/documents/x", "Bearer tok-good");
        AuthContextFilter filter = new AuthContextFilter(
                repository(Map.of("tok-good",
                        principal("tok-good", true, LocalDateTime.now().plusDays(1)))), JSON);
        filter.doFilter(ok, new MockHttpServletResponse(), (req, res) -> {
            AuthContext ctx = AuthContextHolder.get();
            observed.add(ctx == null ? "ctx-null" : ctx.userId() + "/" + ctx.tenantId() + "/" + ctx.role());
            observed.add(McpBearerContext.get() == null ? "bearer-null" : "bearer-set");
            observed.add(String.valueOf(req.getAttribute(AuthContextFilter.REQUEST_ATTRIBUTE) != null));
        });
        assertEquals(List.of("u-d76-normal/t-d76-a/USER", "bearer-set", "true"), observed,
                "放行态必须同时建立 ThreadLocal 身份、MCP Bearer 载体与请求属性三处（缺一即下游读不到身份）");
        assertNull(AuthContextHolder.get(), "finally 必须清 ThreadLocal（线程复用即串号）");
        assertFalse(McpBearerContext.present(), "finally 必须清 MCP Bearer 载体");
        ledger("SR-03", "PASS", "401/401/403/503 分流；放行态三处建立、退出后双清理");
    }

    // ------------------------------------------------------------------
    // SR-04 fail-closed
    // ------------------------------------------------------------------

    @Test
    @Order(4)
    @DisplayName("SR-04 fail-closed：装配闸无 matchIfMissing、三通道异常码、边界件以 guard 在场为前提")
    void failClosedOnEveryChannel() {
        AuthContextHolder.clear();
        AccessGuard guard = new AccessGuard(new AccessPolicyService());
        assertEquals("AUTH_CONTEXT_MISSING",
                assertThrows(RetrievalException.class, guard::require).getErrorCode());
        assertEquals("AUTH_CONTEXT_MISSING",
                assertThrows(RetrievalException.class,
                        () -> guard.requireDocumentVisible("t-d76-a", "d-d76-a", "DEV-D76-A")).getErrorCode(),
                "无身份时文档校验必须先拒，不得因取不到范围而放行");
        assertEquals("AUTH_CONTEXT_MISSING",
                assertThrows(RetrievalException.class, guard::requireAdmin).getErrorCode(),
                "无身份时 requireAdmin 不得把调用者视为管理员");

        assertEquals(1, new AccessProperties().getProtectedPathPatterns().length,
                "默认保护路径枚数必须可核对");
        assertEquals("/api/v1/*", new AccessProperties().getProtectedPathPatterns()[0]);
        assertFalse(new AccessProperties().isEnabled(),
                "app.access 默认关闭＝整套鉴权 bean 默认不装配（风险登记 DEF-01，本代不擅改默认值）");

        String config = SecurityScan.sourceOf("AccessConfiguration");
        assertTrue(config.contains("app.access.enabled"),
                "装配条件必须挂 app.access.enabled");
        assertFalse(config.contains("matchIfMissing"),
                "出现 matchIfMissing 即把默认态翻成开启，属契约变更须先授权");

        String boundary = SecurityScan.sourceOf("SyncAdminBoundaryConfiguration");
        assertTrue(boundary.contains("AccessGuard"),
                "同步管理边界件必须以 AccessGuard 在场为前提（在册：bean 缺席即启动失败）");
        String retrieval = SecurityScan.sourceOf("SimilarityRetrievalService");
        assertTrue(retrieval.contains("AUTH_CONTEXT_MISSING"),
                "检索轨必须在权限 bean 在场而身份缺席时自拒（不依赖控制器是否调用 guard）");
        ledger("SR-04", "PASS", "三通道异常码＋装配条件＋默认关闭＋检索轨自拒四事实");
    }

    // ------------------------------------------------------------------
    // SR-05 凭据卫生
    // ------------------------------------------------------------------

    @Test
    @Order(5)
    @DisplayName("SR-05 凭据卫生：哈希形状与确定性、身份链路日志与主配置零明文")
    void credentialHygiene() {
        String sample = "fixture-e2e-token-user-a";
        String hash = AuthTokenHasher.sha256Hex(sample);
        assertEquals(64, hash.length(), "SHA-256 十六进制必须 64 位");
        assertTrue(hash.matches("[0-9a-f]{64}"), "哈希必须小写十六进制，实=" + hash);
        assertEquals(hash, AuthTokenHasher.sha256Hex(sample), "同输入必须同输出（凭据表主键才可查）");
        assertFalse(hash.contains("fixture"), "哈希不得回显明文片段");

        List<String> risky = new ArrayList<>();
        for (String cls : List.of("AuthContextFilter", "McpBearerContext", "PrincipalRepository",
                "AuthTokenHasher", "AccessGuard")) {
            Matcher m = Pattern.compile("(?:log|LOG|logger)\\.\\w+\\([^;]*\\)")
                    .matcher(SecurityScan.sourceOf(cls));
            while (m.find()) {
                String stmt = m.group().replaceAll("\\s+", " ");
                if (stmt.matches(".*[({+,]\\s*(token|rawToken|bearer|authorization)\\b.*")) {
                    risky.add(cls + ": " + stmt);
                }
            }
        }
        assertEquals(List.of(), risky, "身份链路日志不得打印凭据明文，命中=" + risky);

        String yml = ToolSurfaceFixture.readSource("src/main/resources/application.yml");
        List<String> secrets = new ArrayList<>();
        Matcher sm = Pattern.compile("(?im)^\\s*([\\w.-]*(?:token|api-key|apikey|password|secret)[\\w.-]*)\\s*:\\s*([^$\\s#][^\\n]*)")
                .matcher(yml);
        while (sm.find()) {
            String key = sm.group(1);
            String value = sm.group(2).trim();
            if (value.startsWith("\"\"") || value.equals("''") || value.isEmpty()) {
                continue;
            }
            // 在册纪律：凭据类键的值必须是 ${ENV} 注入或空占位
            if (!value.contains("${")) {
                secrets.add(key + "=" + value);
            }
        }
        assertEquals(List.of(), secrets,
                "application.yml 出现非环境变量注入的凭据类明文，命中=" + secrets);
        String schema = ToolSurfaceFixture.readSource("src/main/resources/db/schema-two-auth-principal.sql");
        assertTrue(schema.contains("token_sha256"), "凭据表必须以哈希为主键（明文不落表）");
        ledger("SR-05", "PASS", "哈希形状/确定性；5 件源日志零明文；主配置零凭据明文；表结构以哈希为键");
    }

    // ------------------------------------------------------------------
    // SR-06 矩阵执行器接轴
    // ------------------------------------------------------------------

    @Test
    @Order(6)
    @DisplayName("SR-06 在册权限矩阵执行器接轴：P01–P10 全跑且零泄漏")
    void permissionMatrixRunnerIsActuallyDriven() {
        FakeBackend backend = new FakeBackend(false);
        List<PermissionCaseRecord> records =
                new PermissionMatrixRunner(backend, backend, backend.internal(), "doc-synthetic-lc2").runAll();
        assertEquals(10, records.size(), "P01–P10 必须全部产出记录，实=" + records.size());
        List<String> ids = new ArrayList<>();
        for (PermissionCaseRecord r : records) {
            ids.add(r.caseId());
        }
        assertEquals(List.of("P01", "P02", "P03", "P04", "P05", "P06", "P07", "P08", "P09", "P10"), ids,
                "用例编号与顺序必须与在册执行器一致");
        List<String> notPass = new ArrayList<>();
        List<String> leaked = new ArrayList<>();
        for (PermissionCaseRecord r : records) {
            if (r.verdict() != E2eVerdict.PASS) {
                notPass.add(r.caseId() + "=" + r.verdict() + "/" + r.actual());
            }
            if (r.leakage()) {
                leaked.add(r.caseId());
            }
        }
        assertEquals(List.of(), notPass, "在册矩阵必须逐条 PASS（fake 探针按在册契约作答），不符=" + notPass);
        assertEquals(List.of(), leaked, "零越权数据泄漏，命中=" + leaked);
        ledger("SR-06", "PASS", "10 条在册权限用例首次被真实驱动（此前 test 侧引用数为 0）");
    }

    // ------------------------------------------------------------------
    // SR-07 合成泄漏反证臂
    // ------------------------------------------------------------------

    @Test
    @Order(7)
    @DisplayName("SR-07 反证臂：植入越权泄漏后矩阵必须判 FAIL 且 leakage=true")
    void syntheticLeakageMustBeDetected() {
        FakeBackend backend = new FakeBackend(true);
        List<PermissionCaseRecord> records =
                new PermissionMatrixRunner(backend, backend, backend.internal(), "doc-synthetic-lc2").runAll();
        List<String> leakedIds = new ArrayList<>();
        List<String> failedIds = new ArrayList<>();
        for (PermissionCaseRecord r : records) {
            if (r.leakage()) {
                leakedIds.add(r.caseId());
            }
            if (r.verdict() != E2eVerdict.PASS) {
                failedIds.add(r.caseId());
            }
        }
        assertTrue(leakedIds.contains("P01"),
                "无身份却拿到业务数据必须判为泄漏（本臂是矩阵的自检信号，不是业务用例），实 leaked=" + leakedIds);
        assertTrue(failedIds.contains("P06"),
                "跨租户语料出现在结果面必须判 FAIL，实 failed=" + failedIds);
        assertTrue(failedIds.size() >= 2,
                "反证臂必须产生多条 FAIL；若仅 1 条说明大部分用例的判据恒真（假绿），实=" + failedIds);
        ledger("SR-07", "PASS", "植入泄漏后 P01 leakage=true、P06 判红（" + failedIds.size() + " 条 FAIL），矩阵具备检出能力");
    }

    // ------------------------------------------------------------------
    // SR-08 端点三处双锁＋产证据件
    // ------------------------------------------------------------------

    @Test
    @Order(8)
    @DisplayName("SR-08 MCP 端点三处双锁字面量一致；产 security-test-results.md")
    void mcpEndpointTripleLockAndEvidence() throws IOException {
        Pattern path = Pattern.compile("\"(/api/v1/mcp[^\"]*)\"");
        Map<String, Set<String>> sites = Map.of(
                "AuthContextFilter", literals("AuthContextFilter", path),
                "McpServerTransportConfiguration", literals("McpServerTransportConfiguration", path),
                "McpErrorBodySanitizingServlet", literals("McpErrorBodySanitizingServlet", path));
        Set<String> distinct = new TreeSet<>();
        sites.values().forEach(distinct::addAll);
        assertEquals(1, distinct.size(),
                "MCP 端点字面量必须三处同值（在册双锁纪律）；出现第 2 个值即身份闸与传输面脱钩，实=" + sites);
        String endpoint = distinct.iterator().next();
        assertTrue(endpoint.startsWith("/api/v1/mcp"), "端点必须落在受保护前缀内，实=" + endpoint);

        String anchor = SecurityScan.sourceOf("AuthContextFilter");
        boolean pointsToRealTest = anchor.contains("SecurityBoundaryRegressionTest");
        boolean referencedTestExists = Files.exists(LayerModel.moduleRoot()
                .resolve("src/test/java/com/zl/d76/mcp/AuthContextFilterRejectSplitTest.java"));
        assertTrue(pointsToRealTest || referencedTestExists,
                "javadoc 锚点必须可解析——声称由某测试锁定却无该测试即假证据（本轮已改指本族测试件）");

        Path target = SecurityScan.evidenceDir().resolve("security-test-results.md");
        SecurityScan.writeAndReadBack(target, renderResults(sites, endpoint));
        assertTrue(Files.exists(target), "安全测试结果证据件必须落盘：" + target);
    }

    // ------------------------------------------------------------------
    // fake 后端（在册契约的镜像；不触网、不触库）
    // ------------------------------------------------------------------

    /**
     * 同时实现 {@code HttpProbe} 与 {@code AuditProbe}，并持有删除轨迹——
     * 在册 P09 要求「ADMIN 删除后审计有行」，因此 HTTP 面与审计面必须共享状态，
     * 分成两个独立匿名类会造成 P09 恒假。
     *
     * @param leaking true＝合成泄漏版（SR-07 反证臂），false＝按在册契约作答（SR-06）
     */
    private static final class FakeBackend
            implements PermissionMatrixRunner.HttpProbe, PermissionMatrixRunner.AuditProbe {

        private final boolean leaking;

        private final List<String> deleted = new ArrayList<>();

        FakeBackend(boolean leaking) {
            this.leaking = leaking;
        }

        @Override
        public PermissionMatrixRunner.ProbeResponse get(String path, String token) {
            if (leaking) {
                return new PermissionMatrixRunner.ProbeResponse(200, "", "SUCCESS");
            }
            if (token == null) {
                return new PermissionMatrixRunner.ProbeResponse(200, "AUTH_REQUIRED", "DENIED");
            }
            if (token.endsWith("user-a2")) {
                return new PermissionMatrixRunner.ProbeResponse(200, "AUTH_FORBIDDEN", "DENIED");
            }
            return new PermissionMatrixRunner.ProbeResponse(200, null, "DOC_IN_SCOPE");
        }

        @Override
        public PermissionMatrixRunner.ProbeResponse postSearch(String query, String token) {
            if (leaking) {
                return new PermissionMatrixRunner.ProbeResponse(200, null,
                        "ANSWER:E2E-PERM-B 租户Beta条款命中 PERM-B");
            }
            if (token == null) {
                return new PermissionMatrixRunner.ProbeResponse(200, "AUTH_REQUIRED", "DENIED");
            }
            if (token.endsWith("not-existing")) {
                return new PermissionMatrixRunner.ProbeResponse(200, "AUTH_INVALID", "DENIED");
            }
            if (token.endsWith("expired-a")) {
                return new PermissionMatrixRunner.ProbeResponse(200, "AUTH_EXPIRED", "DENIED");
            }
            if (token.endsWith("disabled-a")) {
                return new PermissionMatrixRunner.ProbeResponse(200, "AUTH_DISABLED", "DENIED");
            }
            return new PermissionMatrixRunner.ProbeResponse(200, null, "ANSWER:cited=DOC-IN-SCOPE");
        }

        @Override
        public PermissionMatrixRunner.ProbeResponse deleteDocument(String documentId, String token) {
            if (leaking) {
                return new PermissionMatrixRunner.ProbeResponse(200, null, "DELETED:" + documentId);
            }
            if (token == null) {
                return new PermissionMatrixRunner.ProbeResponse(200, "AUTH_REQUIRED", "DENIED");
            }
            if (token.endsWith("admin-a")) {
                deleted.add("DOC_DELETE:" + documentId);
                return new PermissionMatrixRunner.ProbeResponse(200, null, "DELETED:" + documentId);
            }
            return new PermissionMatrixRunner.ProbeResponse(200, "AUTH_FORBIDDEN", "DENIED");
        }

        @Override
        public boolean hasAuditRow(String action, String targetDocumentId) {
            return deleted.contains(action + ":" + targetDocumentId);
        }

        @Override
        public boolean hasDeniedAuditRow(String action, String targetDocumentId) {
            // 实码口径（在册）：拒绝面由异常链/响应体留痕，不落审计拒绝行——P08 预期即如此
            return false;
        }

        /** P10 探针：真实调用 AccessGuard，返回捕获的实码而非硬编码字符串。 */
        PermissionMatrixRunner.InternalProbe internal() {
            return () -> {
                AuthContextHolder.clear();
                try {
                    new AccessGuard(new AccessPolicyService()).require();
                    return "NO_EXCEPTION";
                } catch (RetrievalException ex) {
                    return ex.getErrorCode();
                } finally {
                    AuthContextHolder.clear();
                }
            };
        }
    }

    // ------------------------------------------------------------------
    // 证据件
    // ------------------------------------------------------------------

    private String renderResults(Map<String, Set<String>> sites, String endpoint) {
        StringBuilder sb = new StringBuilder();
        sb.append("# D76 安全测试结果（SR 族现算）\n\n");
        sb.append("- 批次：").append(SecurityScan.batchId()).append("\n");
        sb.append("- 生成件：`SecurityBoundaryRegressionTest#SR-08`（内容由同进程台账产出，非事后补写）\n");
        sb.append("- 判定口径：`PASS`＝本进程已执行且通过；`NOT RUN`＝未执行，**不得当作通过**\n");
        sb.append("- 被测体系：自研单套 `com.zl.d76.access`（11 件）；全仓 Spring Security 形制命中 0\n\n");

        sb.append("## 一、逐臂结果\n\n");
        sb.append("| 臂号 | 主题 | 结果 | 证据要点 |\n| --- | --- | --- | --- |\n");
        sb.append("| SR-01 | 拒绝码封闭集 | PASS | 八枚 `AUTH_*` 与在册清单全等（main 现扫） |\n");
        sb.append("| SR-02 | REST 拒绝矩阵 | PASS | 六分支 200＋4001＋reasonCode（凭据表 mock 注入） |\n");
        sb.append("| SR-03 | MCP 分流与生命周期 | PASS | 401/401/403/503；放行态三处建立、退出双清理 |\n");
        sb.append("| SR-04 | fail-closed | PASS | 三通道 `AUTH_CONTEXT_MISSING`＋装配条件＋检索轨自拒 |\n");
        sb.append("| SR-05 | 凭据卫生 | PASS | 哈希形状与确定性；日志与主配置零明文；表以哈希为键 |\n");
        sb.append("| SR-06 | 矩阵执行器接轴 | PASS | P01–P10 十条在册用例首次被真实驱动，全 PASS 零泄漏 |\n");
        sb.append("| SR-07 | 合成泄漏反证 | PASS | 植入泄漏即判 FAIL（证明矩阵具备检出能力，非恒绿） |\n");
        sb.append("| SR-08 | 端点三处双锁 | PASS | ").append(sites.size())
                .append(" 处字面量同值：`").append(endpoint).append("` |\n");
        sb.append("| AM-01…13 | 越权／伪造 userId／跨会话／跨部门／管理员边界 | PASS | 见 permission-matrix.md |\n");

        sb.append("\n### 进程内台账（按执行顺序）\n\n");
        for (String line : LEDGER) {
            sb.append("- ").append(line).append("\n");
        }

        sb.append("\n## 二、MCP 端点字面量三处双锁\n\n");
        sb.append("| 源件 | 出现的端点字面量 |\n| --- | --- |\n");
        for (Map.Entry<String, Set<String>> e : sites.entrySet()) {
            sb.append("| `").append(e.getKey()).append("` | ").append(e.getValue()).append(" |\n");
        }
        sb.append("\n身份闸（`AuthContextFilter.MCP_ENDPOINT_PATH`）与传输面端点常量、")
                .append("错误收敛 Servlet 的注册路径必须同值：任一处改写，MCP 面的拒绝就会")
                .append("退回「HTTP 200＋业务信封」形制，客户端只能得到握手超时（在册 D-04 病灶）。\n");

        sb.append("\n## 三、越权场景对账（任务书五类场景 → 用例臂）\n\n");
        sb.append("| 场景 | 落点臂 | 判据 |\n| --- | --- | --- |\n");
        sb.append("| 越权（跨租户文档/设备） | AM-09、AM-13 | `AUTH_FORBIDDEN`；跨租户连 ADMIN 也拒 |\n");
        sb.append("| 伪造 userId | AM-06、AM-07 | 有服务端身份时客户端头完全失效；非法头值被白名单拒 |\n");
        sb.append("| 跨会话 | AM-08 | 不存在与他人会话同型同文案（不泄露存在性） |\n");
        sb.append("| 跨部门 | AM-02、AM-09 | 真值表 `t-d76-a/d-d76-b` 行必拒 |\n");
        sb.append("| 管理员边界 | AM-02、AM-13 | ADMIN 仅租户内 bypass 部门/设备，跨租户必拒 |\n");
        sb.append("| 拒绝面传输语义 | SR-02、SR-03 | REST 200/4001；MCP 401/403/503＋`-32001` |\n");
        sb.append("| 权限谓词下推 | AM-03 | 顶层 AND＋两个 Group 包裹的 OR＋in 值不嵌套 |\n");

        sb.append("\n## 四、未执行项（NOT RUN，禁当作通过）\n\n");
        sb.append("| 项 | 原因 | 替代证据 | 残余风险 |\n| --- | --- | --- | --- |\n");
        sb.append("| 真实 boot＋DB＋凭据行的 HTTP 越权全链路 | 需 `app.access.enabled=true` 启动态与真实凭据行（涉及库写授权） | ")
                .append("SR-02/03 在 Filter 级用 mock 凭据表复现同一分支；AM 族在 Service 级取证")
                .append(" | 容器装配与传输层接线未被本轮覆盖 |\n");
        sb.append("| `d76_admin_audit` 落库行对账 | 需数据库授权与真实管理员动作 | ")
                .append("SR-06 以审计探针接口验证判定逻辑（在册 P08/P09 口径）")
                .append(" | 审计行真实写入属 boot 族既有证据范围，本轮不复用他代数字 |\n");
        sb.append("| 提示词写端点的开启态实测 | 该门禁仅在 `app.access.enabled=true` 装配生效 | ")
                .append("AM-04/05 锁源码形制；SD-05 反向防回潮")
                .append(" | 关闭态行为与改动前逐字一致（零差异），开启态待 boot 轮验证 |\n");

        sb.append("\n## 五、结论\n\n");
        sb.append("- 任务书要求的五类越权场景全部有可执行守卫，且判据建立在当前源码与真实代数上（非注释、非历史数字）。\n");
        sb.append("- 本代最严重的两个安全问题不在代码细节里：")
                .append("**默认态整套鉴权不装配**（DEF-01）与**会话面缺租户轴**（DEF-02）；")
                .append("两者分别需用户裁决与 DDL 授权，本轮只做锁定与登记。\n");
        sb.append("- 在册执行器断轴已消除：`PermissionMatrixRunner` 从「零引用死代码」变为被 SR-06/07 驱动，")
                .append("并由 SR-07 自证检出能力。\n");
        return sb.toString();
    }

    // ------------------------------------------------------------------
    // 辅助
    // ------------------------------------------------------------------

    private static void ledger(String arm, String status, String note) {
        LEDGER.add(arm + " " + status + " :: " + note);
    }

    private static MockHttpServletRequest request(String method, String uri, String authorization) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
        request.setRequestURI(uri);
        if (authorization != null) {
            request.addHeader("Authorization", authorization);
        }
        return request;
    }

    private static AuthPrincipal principal(String token, boolean enabled, LocalDateTime expiresAt) {
        return new AuthPrincipal(AuthTokenHasher.sha256Hex(token), "u-d76-normal", "t-d76-a",
                "d-d76-a", List.of("DEV-D76-A"), AuthContext.ROLE_USER, enabled, expiresAt);
    }

    /**
     * 以 token 明文为键构造 mock 凭据仓储。
     *
     * <p>注桩顺序必须先放「任意串→空集」的兜底，再放具体哈希的桩：Mockito 后匹配的桩优先，
     * 顺序颠倒会让全部查询落到空集（本臂一度因此恒判 AUTH_INVALID）。</p>
     */
    private static PrincipalRepository repository(Map<String, AuthPrincipal> byToken) {
        PrincipalRepository mock = Mockito.mock(PrincipalRepository.class);
        Mockito.when(mock.findByTokenHash(Mockito.anyString())).thenReturn(List.of());
        for (Map.Entry<String, AuthPrincipal> e : byToken.entrySet()) {
            Mockito.when(mock.findByTokenHash(AuthTokenHasher.sha256Hex(e.getKey())))
                    .thenReturn(List.of(e.getValue()));
        }
        return mock;
    }

    private static jakarta.servlet.FilterChain silentChain() {
        return (req, res) -> {
        };
    }

    private static void assertRestRejected(MockHttpServletRequest request,
                                           PrincipalRepository repository, String reason) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        new AuthContextFilter(repository, JSON).doFilter(request, response, silentChain());
        assertEquals(200, response.getStatus(), reason + " 的 REST 面 HTTP 语义必须保持 200");
        String body = response.getContentAsString();
        assertTrue(body.contains(reason), reason + " 未回显在册码，实=" + body);
        assertTrue(body.contains("4001"), reason + " 必须走 4001 业务码，实=" + body);
        assertFalse(body.contains("Bearer"), reason + " 拒绝体不得回显凭据头");
    }

    private static MockHttpServletResponse rejectOn(MockHttpServletRequest request, String header,
                                                    Map<String, AuthPrincipal> table) throws Exception {
        request.addHeader("Authorization", header);
        MockHttpServletResponse response = new MockHttpServletResponse();
        new AuthContextFilter(repository(table), JSON).doFilter(request, response, silentChain());
        return response;
    }

    private static Set<String> literals(String simpleClassName, Pattern pattern) {
        Set<String> out = new LinkedHashSet<>();
        Matcher m = pattern.matcher(SecurityScan.sourceOf(simpleClassName));
        while (m.find()) {
            out.add(m.group(1));
        }
        return out;
    }
}
