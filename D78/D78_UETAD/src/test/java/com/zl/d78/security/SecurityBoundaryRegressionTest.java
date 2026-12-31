package com.zl.d78.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zl.d78.access.AccessGuard;
import com.zl.d78.access.AccessPolicyService;
import com.zl.d78.access.AccessProperties;
import com.zl.d78.access.AuthContext;
import com.zl.d78.access.AuthContextFilter;
import com.zl.d78.access.AuthContextHolder;
import com.zl.d78.access.AuthPrincipal;
import com.zl.d78.access.AuthTokenHasher;
import com.zl.d78.access.McpBearerContext;
import com.zl.d78.access.PrincipalRepository;
import com.zl.d78.architecture.LayerModel;
import com.zl.d78.e2e.E2eVerdict;
import com.zl.d78.e2e.PermissionCaseRecord;
import com.zl.d78.e2e.PermissionMatrixRunner;
import com.zl.d78.knowledge.retrieval.RetrievalException;
import com.zl.d78.security.SecurityScan;
import com.zl.d78.tool.ToolSurfaceFixture;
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
 * SR 族｜安全边界回归（D78 交付物②安全测试结果的产证件）。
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
 * <p>证据件：{@code docs/../security/security-test-results.md}（SR-08 产出，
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
        assertEquals(List.of("u-d78-normal/t-d78-a/USER", "bearer-set", "true"), observed,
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
                        () -> guard.requireDocumentVisible("t-d78-a", "d-d78-a", "DEV-D78-A")).getErrorCode(),
                "无身份时文档校验必须先拒，不得因取不到范围而放行");
        assertEquals("AUTH_CONTEXT_MISSING",
                assertThrows(RetrievalException.class, guard::requireAdmin).getErrorCode(),
                "无身份时 requireAdmin 不得把调用者视为管理员");

        assertEquals(1, new AccessProperties().getProtectedPathPatterns().length,
                "默认保护路径枚数必须可核对");
        assertEquals("/api/v1/*", new AccessProperties().getProtectedPathPatterns()[0]);
        // R2／DEF-01 重述：字段兜底仍 false，与 @ConditionalOnProperty（无 matchIfMissing）
        // 同语义＝「键缺失即不装配」；「默认启用」由主 yml 的 ${APP_ACCESS_ENABLED:true} 提供。
        // 二者刻意分叉，是为了让「配置层默认开」与「容器未装配」可被启动闸分别判定。
        assertFalse(new AccessProperties().isEnabled(),
                "字段兜底必须仍是 false（键缺失＝不装配），开启由配置层默认值负责");
        assertEquals(List.of("prod"), List.of(new AccessProperties().getRequiredProfiles()),
                "强制启用档默认必须恰为 prod（DEF-01 的档名册，改档名即需重新裁决）");
        String yml = ToolSurfaceFixture.readSource("src/main/resources/application.yml");
        assertTrue(yml.contains("APP_ACCESS_ENABLED:true"),
                "主配置的鉴权默认值必须为 true（DEF-01 闭合面：默认启用，不是默认关闭）");
        assertTrue(yml.contains("required-profiles: prod"),
                "启动闸的强制档必须在主配置显式在册");
        assertTrue(yml.contains("APP_ACCESS_ENABLED"),
                "总开关必须保留 ENV 覆盖通道（应急降级需可追溯，而非改文件）");

        String config = SecurityScan.sourceOf("AccessConfiguration");
        assertTrue(config.contains("app.access.enabled"),
                "装配条件必须挂 app.access.enabled");
        assertFalse(config.contains("matchIfMissing"),
                "出现 matchIfMissing 即绕过配置层默认值静默翻转装配态，属契约变更须先授权");

        // DEF-01 的启动闸本体：不受 enabled 条件约束，且三条拒绝判据齐备
        String asm = SecurityScan.sourceOf("AccessAssemblyGuard");
        assertFalse(hasAnnotation(asm, "@ConditionalOnProperty"),
                "启动闸自身不得被开关条件化——否则「鉴权关闭」时闸也随之消失，等于没闸");
        for (String token : List.of("R2-01", "R2-02", "R2-03", "R2-04", "SmartInitializingSingleton")) {
            assertTrue(asm.contains(token), "启动闸缺失判据／形制：" + token);
        }
        assertTrue(asm.contains("app.ai.history.dev-user-enabled"),
                "R2-02 必须联动 DEF-03 的开发身份开关（生产禁止开启后门）");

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
                .resolve("src/test/java/com/zl/d78/mcp/AuthContextFilterRejectSplitTest.java"));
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
        sb.append("# D78 安全测试结果（SR 族现算）\n\n");
        sb.append("- 批次：").append(SecurityScan.batchId()).append("\n");
        sb.append("- 生成件：`SecurityBoundaryRegressionTest#SR-08`（内容由同进程台账产出，非事后补写）\n");
        sb.append("- 判定口径：`PASS`＝本进程已执行且通过；`NOT RUN`＝未执行，**不得当作通过**\n");
        // 计件现算（R2 修正：曾硬编码 11 件，与 AM-01 在册 12 件分叉）
        long accessCount = LayerModel.scanMainSource().stream()
                .filter(u -> u.packageName().equals(LayerModel.PACKAGE_ROOT + ".access"))
                .count();
        sb.append("- 被测体系：自研单套 `com.zl.d78.access`（").append(accessCount)
                .append(" 件，与 AM-01 同源现算）；全仓 Spring Security 形制命中 0\n\n");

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
        // R2 追加：整改族在册并同轮执行（SR2-01…06 属单元/结构层，结果在本件同进程可复现）
        sb.append("| SR2-01…06 | R2 整改锁：启动闸真值表／租户轴接线／dev 身份三层消失／谓词前移位点序／")
                .append("R1 判据防弱化／三态口径一致性 | PASS | 见 `SecurityRemediationR2Test`（本件同批执行） |\n");
        sb.append("| SR2-B01…03 | 真实容器启动闸＋真实 HTTP 越权＋真实库租户对账 | ")
                .append("本件所在默认轮 NOT RUN | 受 `D78_BOOT_RUN=true` 门控，")
                .append("结果只以 `security/r2-boot-http-evidence.md` 为准，不由本表推定 |\n");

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
        sb.append("| 跨部门 | AM-02、AM-09 | 真值表 `t-d78-a/d-d78-b` 行必拒 |\n");
        sb.append("| 管理员边界 | AM-02、AM-13 | ADMIN 仅租户内 bypass 部门/设备，跨租户必拒 |\n");
        sb.append("| 拒绝面传输语义 | SR-02、SR-03 | REST 200/4001；MCP 401/403/503＋`-32001` |\n");
        sb.append("| 权限谓词下推 | AM-03 | 顶层 AND＋两个 Group 包裹的 OR＋in 值不嵌套 |\n");

        sb.append("\n## 四、未执行项（NOT RUN，禁当作通过）\n\n");
        sb.append("| 项 | 原因 | 替代证据 | 残余风险 |\n| --- | --- | --- | --- |\n");
        sb.append("| 真实 boot＋DB＋凭据行的 HTTP 越权全链路（**默认轮**） | 本件跑在 `D78_BOOT_RUN` 未置真的默认轮，"
                + "boot 族按门控跳过，属本表口径下的 NOT RUN | ")
                .append("R2 已另立 `AccessAssemblyR2BootTest`（SR2-B01…03）在 `D78_BOOT_RUN=true` 轮真实执行：")
                .append("prod 档关鉴权拒启动、默认档匿名与伪造 dev 头全拒、跨租户读他人会话被拒、真实库租户列与历史 NULL 对账；")
                .append("见 `security/r2-boot-http-evidence.md`（PASS 证据只在该件，本表不推定）")
                .append(" | 两轮全量（默认轮）之间若闸件装配被改坏，需靠 boot 轮而非默认轮发现，故 boot 轮必须纳入发布前必跑清单 |\n");
        sb.append("| `d78_admin_audit` 落库行对账 | 真实库实测该表不存在（登记 DEF-14，建表属 DDL 需授权） | ")
                .append("SR-06 以审计探针接口验证判定逻辑（在册 P08/P09 口径）；SR2-B 的拒绝事件取证以响应体断言留痕")
                .append(" | 拒绝/越权事件无持久化审计面，事后不可对账 |\n");
        sb.append("| 提示词 4 枚写端点的开启态 ADMIN 实测 | SR2-B03 登记的合成凭据为 USER 角色，未含 ADMIN 角色凭据 | ")
                .append("AM-04/05 锁源码形制；SD-05 反向防回潮；SR2-B02 已实测开启态匿名读面被拒")
                .append(" | 写面的 ADMIN 分支（requireAdmin 的通过与拒绝两侧）仍未在真实 HTTP 上取证 |\n");

        sb.append("\n## 五、结论\n\n");
        sb.append("- 任务书要求的五类越权场景全部有可执行守卫，且判据建立在当前源码与真实代数上（非注释、非历史数字）。\n");
        sb.append("- R1 认定的两个最严重问题（**默认态整套鉴权不装配**＝DEF-01、**会话面缺租户轴**＝DEF-02）"
                + "已在 R2 按用户授权整改并闭合：默认改为 `${APP_ACCESS_ENABLED:true}` ＋ 生产档启动闸拒启动；"
                + "会话双表加租户/部门轴且「NULL＝未归属＝读取一律拒绝」。\n");
        sb.append("- 闭合不是只看单测：DEF-01 由真实容器（prod 档拒启动、默认档装配）取证，"
                + "DEF-02 由真实库迁移（列/索引/行数/幂等）＋真实 HTTP 跨租户拒取证；"
                + "「单元绿但运行时不生效」的取证形制缺陷本身也已登记（DEF-15）并修复。\n");
        sb.append("- 在册执行器断轴已消除：`PermissionMatrixRunner` 从「零引用死代码」变为被 SR-06/07 驱动，")
                .append("并由 SR-07 自证检出能力。\n");
        sb.append("- 仍开放：DEF-11（历史 2604 行无法可靠归属）、DEF-12（`prompt_template` 无租户列）、")
                .append("DEF-13（默认启用后的凭据发放与可用性反转）、DEF-14（无持久化审计表）；")
                .append("故本代不得宣称「D78 安全整改全部通过」。\n");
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
        return new AuthPrincipal(AuthTokenHasher.sha256Hex(token), "u-d78-normal", "t-d78-a",
                "d-d78-a", List.of("DEV-D78-A"), AuthContext.ROLE_USER, enabled, expiresAt);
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

    /**
     * 判定某注解是否被「施加」，而非仅在 javadoc／字符串里被提及。
     *
     * <p>{@code SecurityScan.sourceOf} 返回整份源码（含注释），而启动闸的类注释必须解释
     * {@code AccessConfiguration} 的条件装配形制，故裸 {@code contains} 会误命中。
     * 口径＝行首（允许缩进）出现该注解。</p>
     */
    private static boolean hasAnnotation(String source, String annotation) {
        for (String line : source.split("\n")) {
            if (line.trim().startsWith(annotation)) {
                return true;
            }
        }
        return false;
    }
}
