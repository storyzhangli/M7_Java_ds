package com.zl.d79.security;

import com.zl.d79.access.AccessGuard;
import com.zl.d79.access.AccessPolicyService;
import com.zl.d79.access.AccessPolicyService.PermissionScope;
import com.zl.d79.access.AuthContext;
import com.zl.d79.access.AuthContextHolder;
import com.zl.d79.architecture.LayerModel;
import com.zl.d79.architecture.LayerModel.JavaUnit;
import com.zl.d79.common.ResultCode;
import com.zl.d79.history.ChatHistoryService;
import com.zl.d79.history.config.HistoryProperties;
import com.zl.d79.history.mapper.ChatSessionMapper;
import com.zl.d79.history.mapper.HistoryMessageMapper;
import com.zl.d79.history.po.ChatSessionPO;
import com.zl.d79.knowledge.retrieval.RetrievalException;
import com.zl.d79.security.SecurityScan;
import com.zl.d79.security.SecurityScan.Endpoint;
import com.zl.d79.security.SecurityScan.GuardToken;
import com.zl.d79.tool.ToolSurfaceFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.mockito.Mockito;
import org.springframework.ai.vectorstore.filter.Filter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * AM 族｜访问控制矩阵守卫（主题「认证、授权与数据隔离」交付物①权限矩阵的产证件）。
 *
 * <p><b>本族回答的问题</b>：五个业务面（会话／文档／设备／工单／工具）在 HTTP 入口上
 * 到底有没有门禁、门禁由谁承担、行级判据是否唯一。矩阵不是手写的说明文，而是
 * <b>由 {@code src/main/java} 现扫生成并与在册登记逐字对账</b>——
 * 新增端点未入册即红（防「长了新面没人管」），在册端点门禁被摘掉即红（防回潮）。</p>
 *
 * <p><b>为什么 main 侧只改一处</b>：实测本代已有唯一自研鉴权体系——
 * {@code com.zl.d79.access} 的 {@code AuthContextFilter}（建身份）＋
 * {@link AccessGuard}（判定）＋ {@link AccessPolicyService.PermissionScope}（行级代数），
 * 且全仓零 Spring Security 形制（AM-01 锁定）。任务书要求「复用现有鉴权而非另造一套」，
 * 因此增量只落在两处：把断掉的写面接回既有 guard（提示词面 4 端点，
 * 形制照 {@code TicketApprovalController}／{@code AiSyncController} 的
 * {@code ObjectProvider<AccessGuard>}＋私有门禁件），以及把不可证明的现状锁成守卫。</p>
 *
 * <p>证据件：{@code docs/../security/permission-matrix.md}（AM-13 现算产出）。</p>
 */
@DisplayName("AM 族｜访问控制矩阵（五面入口×门禁承担×代数唯一性）")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class AccessControlMatrixTest {

    private static final List<Endpoint> ENDPOINTS = SecurityScan.endpoints();

    private static final AccessPolicyService POLICY = new AccessPolicyService();

    /** 身份常量复用在册夹具（安全族不得自造第二套身份字面量）。 */
    private static final AuthContext USER = ToolSurfaceFixture.user();

    private static final AuthContext ADMIN = ToolSurfaceFixture.admin();

    /**
     * 在册端点登记，每行＝{@code {key, 业务面, 动作, 承担方式, 承载件}}。
     *
     * <p>承担方式封闭集：{@code CTRL}＝控制器面门禁（直接或经类内私有门禁件一跳）；
     * {@code SVC}＝控制器注入的服务层承载件判定；{@code SVC2}＝两跳以上才落到权限谓词；
     * {@code FLT}＝仅身份闸（{@code AuthContextFilter}）无资源域判定；
     * {@code PUB}＝设计豁免公开面。</p>
     */
    private static final String[][] REGISTRY = {
            {"POST /api/v1/ai/chat", "会话", "INVOKE", "SVC", "ChatHistoryService"},
            {"GET /api/v1/ai/health", "其它", "READ", "PUB", "-"},
            {"POST /api/v1/ai/chat/stream", "会话", "INVOKE", "SVC", "ChatHistoryService"},
            {"POST /api/v1/equipment/chat", "会话+设备", "INVOKE", "SVC", "EquipmentChatService"},
            {"GET /api/v1/ai/sessions", "会话", "READ", "SVC", "ChatHistoryService"},
            {"GET /api/v1/ai/sessions/{sessionId}/messages", "会话", "READ", "SVC", "ChatHistoryService"},
            {"POST /api/v1/hybrid/rag/answer", "检索", "INVOKE", "CTRL", "HybridRagController"},
            {"POST /api/v1/hybrid/retrieval/search", "检索", "READ", "SVC", "HybridSearchService"},
            {"POST /api/v1/hybrid/index/rebuild", "检索", "ADMIN", "CTRL", "HybridSearchController"},
            {"GET /api/v1/knowledge/documents/{documentId}/chunks", "文档", "READ", "CTRL", "KnowledgeDocumentChunkingController"},
            {"GET /api/v1/knowledge/documents/{documentId}/chunks/compare", "文档", "READ", "CTRL", "KnowledgeDocumentChunkingController"},
            {"POST /api/v1/knowledge/documents", "文档", "WRITE", "CTRL", "KnowledgeDocumentController"},
            {"POST /api/v1/knowledge/documents/{documentId}/import", "文档", "WRITE", "CTRL", "KnowledgeDocumentController"},
            {"GET /api/v1/knowledge/documents/{documentId}", "文档", "READ", "CTRL", "KnowledgeDocumentController"},
            {"GET /api/v1/knowledge/documents/{documentId}/pages", "文档", "READ", "CTRL", "KnowledgeDocumentController"},
            {"DELETE /api/v1/knowledge/documents/{documentId}", "文档", "WRITE", "CTRL", "KnowledgeDocumentLifecycleController"},
            {"POST /api/v1/knowledge/documents/{documentId}/versions", "文档", "WRITE", "CTRL", "KnowledgeDocumentLifecycleController"},
            {"GET /api/v1/embeddings/model", "文档", "READ", "CTRL", "EmbeddingController"},
            {"GET /api/v1/knowledge/documents/{documentId}/embeddings", "文档", "READ", "CTRL", "EmbeddingController"},
            {"POST /api/v1/knowledge/retrieval/search", "检索", "READ", "SVC", "SimilarityRetrievalService"},
            {"POST /api/v1/knowledge/retrieval/corpus/index", "检索", "ADMIN", "CTRL", "KnowledgeRetrievalController"},
            {"GET /api/v1/knowledge/sync/status", "运维", "READ", "CTRL", "AiSyncController"},
            {"POST /api/v1/knowledge/sync/retry", "运维", "WRITE", "CTRL", "AiSyncController"},
            {"POST /api/v1/knowledge/sync/consistency", "运维", "ADMIN", "CTRL", "AiSyncController"},
            {"GET /api/v1/knowledge/documents/{documentId}/tables", "文档", "READ", "CTRL", "TableController"},
            {"GET /api/v1/knowledge/tables/{tableId}/rows", "文档", "READ", "CTRL", "TableController"},
            {"GET /api/v1/knowledge/documents/{documentId}/tables/query", "文档", "READ", "CTRL", "TableController"},
            {"POST /api/v1/knowledge/documents/{documentId}/tables/extract", "文档", "ADMIN", "CTRL", "TableController"},
            {"POST /api/v1/knowledge/documents/{documentId}/vector-index", "文档", "WRITE", "CTRL", "VectorIndexController"},
            {"GET /api/v1/knowledge/documents/{documentId}/vector-index", "文档", "READ", "CTRL", "VectorIndexController"},
            {"GET /api/v1/knowledge/documents/{documentId}/vector-index/chunks", "文档", "READ", "CTRL", "VectorIndexController"},
            {"DELETE /api/v1/knowledge/documents/{documentId}/vector-index", "文档", "WRITE", "CTRL", "VectorIndexController"},
            {"POST /api/v1/knowledge/documents/{documentId}/vector-index/recover", "文档", "WRITE", "CTRL", "VectorIndexController"},
            {"POST /api/v1/knowledge/documents/{documentId}/vector-index/retry", "文档", "WRITE", "CTRL", "VectorIndexController"},
            {"POST /api/v1/knowledge/vector-index/reconcile", "运维", "ADMIN", "CTRL", "VectorIndexController"},
            {"GET /api/v1/ai/prompts", "提示词", "READ", "CTRL", "PromptTemplateController"},
            {"GET /api/v1/ai/prompts/{templateId}", "提示词", "READ", "CTRL", "PromptTemplateController"},
            {"GET /api/v1/ai/prompts/{templateId}/versions", "提示词", "READ", "CTRL", "PromptTemplateController"},
            {"POST /api/v1/ai/prompts", "提示词", "WRITE", "CTRL", "PromptTemplateController"},
            {"PUT /api/v1/ai/prompts/{templateId}", "提示词", "WRITE", "CTRL", "PromptTemplateController"},
            {"PATCH /api/v1/ai/prompts/{templateId}/status", "提示词", "WRITE", "CTRL", "PromptTemplateController"},
            {"DELETE /api/v1/ai/prompts/{templateId}", "提示词", "WRITE", "CTRL", "PromptTemplateController"},
            {"GET /api/v1/ai/roles", "提示词", "READ", "CTRL", "PromptTemplateController"},
            {"POST /api/v1/rag/answer", "检索", "INVOKE", "CTRL", "RagController"},
            {"POST /api/v1/rerank/search", "检索", "READ", "SVC", "SimilarityRetrievalService"},
            {"POST /api/v1/ticket-drafts/{draftId}/approval", "工单", "ADMIN", "CTRL", "TicketApprovalController"},
            {"GET /api/v1/ticket-drafts/{draftId}/approval", "工单", "READ", "CTRL", "TicketApprovalController"},
            {"GET /api/v1/ticket-drafts/{draftId}/audit-trail", "工单", "READ", "CTRL", "TicketApprovalController"},
            {"GET /api/v1/tools/catalog", "工具", "READ", "CTRL", "ToolCatalogController"},
            {"GET /api/v1/tools/{name}/schema", "工具", "READ", "CTRL", "ToolCatalogController"},
            {"POST /api/v1/tools/invoke", "工具", "INVOKE", "SVC", "ToolInvokeService"},
            {"POST /api/v1/two/knowledge/retrieval/corpus/index", "检索", "ADMIN", "CTRL", "TwoKnowledgeRetrievalController"},
            {"POST /api/v1/two/knowledge/retrieval/search", "检索", "READ", "CTRL", "TwoKnowledgeRetrievalController"},
            {"GET /api/v1/workflow-runs/{runId}/observation", "运维", "READ", "SVC", "WorkflowObservationQueryService"},
            {"GET /api/v1/ops/metrics", "运维", "READ", "SVC", "OpsMetricsController"},
    };

    /**
     * SVC／SVC2 承载件的最低判据期望（双向核验：登记还在，判据也必须在位）。
     * 未列出的承载件只核验「类仍在册」，其专项事实由 AM-10～AM-12 各自锁定。
     */
    private static final Map<String, GuardToken> CARRIER_TOKENS = carrierTokens();

    private static Map<String, GuardToken> carrierTokens() {
        Map<String, GuardToken> m = new LinkedHashMap<>();
        m.put("ChatHistoryService", GuardToken.CTX);
        m.put("HybridSearchService", GuardToken.SCOPE);
        m.put("SimilarityRetrievalService", GuardToken.CTX);
        m.put("ToolInvokeService", GuardToken.ADMIN);
        // 观测面实码口径：身份只来自 AccessGuard#require()，隔离靠租户行过滤（isVisibleToTenant），
        // 不是 ADMIN——把期望写成 ADMIN 会把在册事实判成缺陷。
        m.put("WorkflowObservationQueryService", GuardToken.REQ);
        return m;
    }

    // ------------------------------------------------------------------
    // AM-01 鉴权体系唯一性
    // ------------------------------------------------------------------

    @Test
    @Order(1)
    @DisplayName("AM-01 身份体系唯一：access 包恰 12 件且全仓零 Spring Security 形制")
    void accessSystemIsSingleSourced() {
        List<String> accessClasses = new ArrayList<>();
        for (JavaUnit u : LayerModel.scanMainSource()) {
            if (u.packageName().equals(LayerModel.PACKAGE_ROOT + ".access")) {
                accessClasses.add(u.simpleName());
            }
        }
        Collections.sort(accessClasses);
        // R2／DEF-01：+AccessAssemblyGuard（鉴权装配启动闸）。
        // 刻意落在既有 access 包而非新建包，保持「全仓唯一鉴权体系」的构件集合可枚举；
        // 本臂由 11 件改 12 件是**在册清单同步**，不是放宽——集合仍要求逐字全等。
        assertEquals(List.of("AccessAssemblyGuard", "AccessConfiguration", "AccessGuard",
                        "AccessPolicyService", "AccessProperties", "AuthContext", "AuthContextFilter",
                        "AuthContextHolder", "AuthPrincipal", "AuthTokenHasher", "McpBearerContext",
                        "PrincipalRepository"),
                accessClasses,
                "身份体系构件集合必须与在册清单全等（增删件须先改本判据并说明理由），实=" + accessClasses);

        List<String> secondSystem = new ArrayList<>();
        for (JavaUnit u : LayerModel.scanMainSource()) {
            for (String mark : List.of("SecurityFilterChain", "@PreAuthorize", "@Secured",
                    "@RolesAllowed", "GrantedAuthority")) {
                if (u.source().contains(mark)) {
                    secondSystem.add(u.simpleName() + " -> " + mark);
                }
            }
        }
        assertEquals(List.of(), secondSystem,
                "本仓鉴权必须单套：出现 Spring Security 形制即「另造一套」，命中=" + secondSystem);
    }

    // ------------------------------------------------------------------
    // AM-02 行级代数唯一权威
    // ------------------------------------------------------------------

    @Test
    @Order(2)
    @DisplayName("AM-02 PermissionScope.allows 真值表：12 行冻结预期逐字对账")
    void permissionScopeTruthTable() {
        PermissionScope normal = POLICY.scopeFor(USER);
        PermissionScope adminScope = POLICY.scopeFor(ADMIN);

        // {行租户, 行部门, 行设备, USER 预期, ADMIN 预期}
        String[][] table = {
                {"t-d79-a", "d-d79-a", "DEV-D79-A", "true", "true"},
                {"t-d79-a", "d-d79-a", "ALL", "true", "true"},
                {"t-d79-a", "ALL", "DEV-D79-A", "true", "true"},
                {"t-d79-a", "ALL", "ALL", "true", "true"},
                {"t-d79-a", "d-d79-b", "DEV-D79-A", "false", "true"},
                {"t-d79-a", "d-d79-a", "DEV-D79-B", "false", "true"},
                {"t-d79-a", "d-d79-a", "DEV-D79-Z", "false", "true"},
                {"t-d79-b", "d-d79-a", "DEV-D79-A", "false", "false"},
                {"t-d79-b", "ALL", "ALL", "false", "false"},
                {"t-d79-a", null, "DEV-D79-A", "false", "true"},
                {"t-d79-a", "d-d79-a", null, "false", "true"},
                {null, "d-d79-a", "DEV-D79-A", "false", "false"},
        };
        List<String> diff = new ArrayList<>();
        for (String[] row : table) {
            boolean gotUser = normal.allows(row[0], row[1], row[2]);
            boolean gotAdmin = adminScope.allows(row[0], row[1], row[2]);
            if (gotUser != Boolean.parseBoolean(row[3])) {
                diff.add("USER 行不符：" + Arrays.toString(row) + " 实=" + gotUser);
            }
            if (gotAdmin != Boolean.parseBoolean(row[4])) {
                diff.add("ADMIN 行不符：" + Arrays.toString(row) + " 实=" + gotAdmin);
            }
        }
        assertEquals(List.of(), diff, "行级判据是唯一权威代数，漂移即三轨不一致：" + diff);
        assertTrue(normal.deptIds().contains(AccessPolicyService.SENTINEL),
                "USER 部门集必须显式含哨兵（null 表示权限空间外，不是「不限」）");
        assertTrue(normal.deviceIds().contains(AccessPolicyService.SENTINEL),
                "USER 设备集必须显式含哨兵");
        assertFalse(normal.admin(), "USER 主体不得自证 admin");
        assertTrue(adminScope.admin(), "ADMIN 主体必须携带 admin 位");
        assertEquals(Set.of(), adminScope.deptIds(), "ADMIN 的部门集应为空（bypass 由 admin 位表达，不靠塞哨兵）");
        assertEquals("tenant=t-d79-a (ADMIN)", POLICY.describeScope(adminScope),
                "ADMIN 的可读描述必须只回显租户（审计面不得泄露部门/设备集）");
    }

    // ------------------------------------------------------------------
    // AM-03 向量路表达式结构锁
    // ------------------------------------------------------------------

    @Test
    @Order(3)
    @DisplayName("AM-03 向量路结构锁：顶层 AND、两处 OR 各自成 Group、IN 值不嵌套")
    void vectorExpressionStructureIsLocked() {
        Filter.Expression root = POLICY.vectorFilter(USER);
        assertNotNull(root, "USER 主体的权限表达式不得为 null");
        assertEquals(Filter.ExpressionType.AND, root.type(),
                "顶层必须是 AND（租户段与两个可选域段串联）");

        List<String> orParents = new ArrayList<>();
        collectOrParents(root, null, orParents);
        Collections.sort(orParents);
        assertEquals(List.of("GROUP", "GROUP"), orParents,
                "USER 表达式恰两处 OR（部门哨兵、设备哨兵），且每个 OR 的直接父节点必须是 Group——"
                        + "父类型清单即「是否已加括号」的机器证据，实=" + orParents);

        List<String> groups = new ArrayList<>();
        collectGroups(root, groups);
        assertEquals(2, groups.size(),
                "每个 OR 子树必须以 b.group(...) 独立成组：Spring AI 1.1.8 的向量转换器只给 Group 加括号，"
                        + "裸 OR 会被展平进 && 链（A&&B||C&&D||E），设备哨兵段恒真即跨租户/跨部门泄漏。"
                        + "在册缺陷由本臂反向锁定，实=" + groups);

        Filter.Expression deviceOr = firstOrUnder(root, "deviceId");
        Object listValue = inOperandList(deviceOr);
        assertTrue(listValue instanceof List, "in(...) 必须解析为列表，实=" + listValue);
        List<?> items = (List<?>) listValue;
        // 在册代数：in(...) 只放真实设备，ALL 哨兵走同一 OR 子树里的独立 eq 分支（不得混进 in）
        assertEquals(USER.deviceScopes().size(), items.size(),
                "设备段 in 列表必须恰等于主体设备集（哨兵另走 eq 分支），实=" + items);
        for (Object o : items) {
            assertFalse(o instanceof List,
                    "in(...) 出现嵌套列表＝List 直传落入 varargs 的在册缺陷复发（必须 toArray()），实=" + items);
            assertTrue(o instanceof String, "设备值必须是字符串，实=" + o);
            assertFalse(AccessPolicyService.SENTINEL.equals(o),
                    "哨兵混进 in(...) 意味着独立 eq 分支丢失，实=" + items);
        }
        assertTrue(containsColumn(root, "tenantId"), "表达式必须含租户段");
        assertTrue(containsColumn(root, "deptId"), "表达式必须含部门段");

        Filter.Expression adminRoot = POLICY.vectorFilter(ADMIN);
        assertEquals(Filter.ExpressionType.EQ, adminRoot.type(),
                "ADMIN 表达式必须退化为单条租户等值（租户内 bypass 部门/设备，绝不 bypass 租户）");
    }

    // ------------------------------------------------------------------
    // AM-04 端点封闭集
    // ------------------------------------------------------------------

    @Test
    @Order(4)
    @DisplayName("AM-04 端点封闭集：现扫端点集合必须与在册登记逐字全等")
    void endpointSetIsClosed() {
        Set<String> live = new TreeSet<>();
        Set<String> seen = new LinkedHashSet<>();
        List<String> duplicated = new ArrayList<>();
        for (Endpoint e : ENDPOINTS) {
            live.add(e.key());
            if (!seen.add(e.key())) {
                duplicated.add(e.key());
            }
        }
        Set<String> frozen = new TreeSet<>();
        for (String[] row : REGISTRY) {
            frozen.add(row[0]);
        }
        List<String> missing = new ArrayList<>(frozen);
        missing.removeAll(live);
        List<String> unregistered = new ArrayList<>(live);
        unregistered.removeAll(frozen);
        assertEquals(List.of(), duplicated, "同一 VERB+PATH 不得有两枚端点，重复=" + duplicated);
        assertTrue(missing.isEmpty(), "在册端点消失（删除或改路径须同步改判据），缺失=" + missing);
        assertTrue(unregistered.isEmpty(),
                "新增端点未入权限矩阵即红（必须先定面／定动作／定承担者再落码）。待补行：\n"
                        + pasteable(unregistered));
        assertEquals(REGISTRY.length, live.size(),
                "登记枚数与实扫枚数必须同值（口径：main 侧控制器方法级映射）");
    }

    // ------------------------------------------------------------------
    // AM-05 承担方式对账
    // ------------------------------------------------------------------

    @Test
    @Order(5)
    @DisplayName("AM-05 承担方式对账：控制器面有判据⇔登记 CTRL，且 SVC 承载件判据仍在位")
    void guardModeMatchesRegistry() {
        Map<String, Endpoint> byKey = new LinkedHashMap<>();
        for (Endpoint e : ENDPOINTS) {
            byKey.put(e.key(), e);
        }
        List<String> drift = new ArrayList<>();
        for (String[] row : REGISTRY) {
            Endpoint e = byKey.get(row[0]);
            assertNotNull(e, "在册端点在扫描结果中缺失：" + row[0]);
            String mode = row[3];
            boolean controllerGuarded = e.guardedInController();
            if ("CTRL".equals(mode)) {
                if (!controllerGuarded) {
                    drift.add(row[0] + " 登记 CTRL 但控制器面零判据（门禁被摘除？）");
                }
            } else if (controllerGuarded) {
                drift.add(row[0] + " 登记 " + mode + " 但控制器面实测判据 " + e.tokens()
                        + "（承担方式已变，须改在册登记并说明，不许改判据迁就）");
            }
            if ("SVC".equals(mode) || "SVC2".equals(mode)) {
                String carrier = row[4];
                if (!SecurityScan.hasClass(carrier)) {
                    drift.add(row[0] + " 的承载件已不存在：" + carrier);
                } else if (CARRIER_TOKENS.containsKey(carrier)
                        && !SecurityScan.classTokens(carrier).contains(CARRIER_TOKENS.get(carrier))) {
                    drift.add(row[0] + " 承载件 " + carrier + " 不再持有 " + CARRIER_TOKENS.get(carrier));
                }
            }
        }
        assertEquals(List.of(), drift, "权限矩阵承担方式漂移：" + drift);
    }

    // ------------------------------------------------------------------
    // AM-06 会话面身份优先级
    // ------------------------------------------------------------------

    @Test
    @Order(6)
    @DisplayName("AM-06 会话面：服务端可信身份优先，owner 不由客户端头决定")
    void sessionOwnerPrefersServerIdentity() {
        ChatHistoryService svc = historyService();
        try {
            AuthContextHolder.restore(USER);
            assertEquals("u-d79-normal", svc.resolveOwner("anybody-else"),
                    "存在服务端身份时客户端头必须完全失效（在册偏差 D5 的防冒读语义）");
            String src = SecurityScan.sourceOf("ChatHistoryService");
            assertTrue(src.contains("AuthContextHolder.get()"),
                    "会话面的优先级必须建立在 AuthContextHolder.get() 上（防整改改道）");
        } finally {
            AuthContextHolder.clear();
        }
    }

    // ------------------------------------------------------------------
    // AM-07 伪造 userId
    // ------------------------------------------------------------------

    @Test
    @Order(7)
    @DisplayName("AM-07 伪造 userId：开发身份入口默认封死，无身份即拒（DEF-03 闭合锁）")
    void forgedUserIdBehaviourIsLocked() {
        AuthContextHolder.clear();
        // 关闭态（默认）：请求头完全不参与判定，无服务端身份一律拒
        ChatHistoryService svc = historyService();
        IllegalArgumentException required = assertThrows(IllegalArgumentException.class,
                () -> svc.resolveOwner(null),
                "无服务端身份且 dev 开关关闭时必须拒绝，不得回退任何匿名 owner");
        assertTrue(required.getMessage().contains(ChatHistoryService.REASON_AUTH_REQUIRED),
                "拒绝原因必须是稳定码 AUTH_REQUIRED，实=" + required.getMessage());
        IllegalArgumentException forged = assertThrows(IllegalArgumentException.class,
                () -> svc.resolveOwner("alice"),
                "DEF-03 闭合点：X-Dev-User 头不能再把调用方变成任意 owner");
        assertTrue(forged.getMessage().contains(ChatHistoryService.REASON_AUTH_REQUIRED),
                "同一稳定码，不因带不带头而区分（防枚举）");

        // 开启态（仅开发/回归档允许）：头值经白名单校验后生效
        HistoryProperties devOn = new HistoryProperties();
        devOn.setDevUserEnabled(true);
        ChatSessionMapper mapper = Mockito.mock(ChatSessionMapper.class);
        ChatHistoryService devSvc = new ChatHistoryService(mapper,
                Mockito.mock(HistoryMessageMapper.class), devOn);
        assertEquals("alice", devSvc.resolveOwner("  alice  "),
                "开启态开发身份头仍可用，保证本地开发与既有回归链路不被本轮打断");
        assertThrows(IllegalArgumentException.class, () -> devSvc.resolveOwner("bad user!"),
                "owner 头必须过字符白名单，越界即拒（不接受静默清洗）");
        assertThrows(IllegalArgumentException.class, () -> devSvc.resolveOwner("x".repeat(65)),
                "owner 头长度上限 64");
        assertThrows(IllegalArgumentException.class, () -> devSvc.resolveOwner("   "),
                "开启态仍拒绝空值：不给匿名归属留后门");
        // 开启态租户来源必须是服务端常量，且不得读取请求值
        assertEquals("dev-tenant", devOn.getDevTenant(),
                "开发态租户取服务端常量 app.ai.history.dev-tenant（客户端无该通道）");
        ChatHistoryService.SessionActor actor = devSvc.currentActor("alice");
        assertEquals("dev-tenant", actor.tenantId(),
                "开发身份模式下的会话租户必须来自服务端常量，实=" + actor.tenantId());

        // 反向防回潮：匿名 owner 通道必须已从代码与配置中移除
        String props = SecurityScan.sourceOf("HistoryProperties");
        assertTrue(props.contains("X-Dev-User"), "开发身份头名必须在册可查，不得散落在调用点");
        assertTrue(props.contains("devUserEnabled"), "独立开关字段必须在册（DEF-03 的开关证据）");
        assertFalse(props.contains("defaultOwner"),
                "匿名 owner 字段必须已移除，回潮即红（这是 DEF-03 的核心修复面）");
        String service = SecurityScan.sourceOf("ChatHistoryService");
        assertFalse(service.contains("getDefaultOwner()"),
                "会话面不得再消费匿名 owner，实命中即 DEF-03 回归");
        String yml = ToolSurfaceFixture.readSource("src/main/resources/application.yml");
        boolean ownerKeyActive = false;
        for (String line : yml.split("\n")) {
            if (line.trim().startsWith("default-owner:")) {
                ownerKeyActive = true;
            }
        }
        assertFalse(ownerKeyActive,
                "主配置不得再出现生效的 default-owner 键（注释中说明其已移除属允许，按行判定）");
        assertTrue(yml.contains("dev-user-enabled: false"),
                "主配置必须显式给出 dev-user-enabled: false 的关闭态默认");
    }

    // ------------------------------------------------------------------
    // AM-08 跨会话
    // ------------------------------------------------------------------

    @Test
    @Order(8)
    @DisplayName("AM-08 跨会话：不存在／未归属／他人会话同型同文案，不泄露资源存在性（DEF-02）")
    void crossSessionAccessIsInvisible() {
        ChatSessionMapper mapper = Mockito.mock(ChatSessionMapper.class);
        ChatHistoryService svc = new ChatHistoryService(mapper,
                Mockito.mock(HistoryMessageMapper.class), new HistoryProperties());

        Mockito.when(mapper.selectOne(Mockito.any())).thenReturn(null);
        IllegalArgumentException absent;
        ChatSessionPO foreign;
        IllegalArgumentException denied;
        try {
            AuthContextHolder.restore(USER);
            absent = assertThrows(IllegalArgumentException.class,
                    () -> svc.requireOwnedSession("u-d79-normal", "sess-not-exists"),
                    "会话不存在必须抛错，不得返回 null 让上层继续跑");

            foreign = new ChatSessionPO();
            foreign.setSessionId("sess-other-user");
            foreign.setOwnerId("someone-else");
            // 行租户与可信租户一致（t-d79-a），仅 owner 不同 → 走 owner 拒绝分支
            foreign.setTenantId(USER.tenantId());
            Mockito.when(mapper.selectOne(Mockito.any())).thenReturn(foreign);
            denied = assertThrows(IllegalArgumentException.class,
                    () -> svc.requireOwnedSession("u-d79-normal", "sess-other-user"),
                    "他人会话必须拒访");

            // DEF-02 核心新增面：tenant_id 为 NULL 的历史行（未归属）必须拒，不得默认放行
            ChatSessionPO unattributed = new ChatSessionPO();
            unattributed.setSessionId("sess-legacy");
            unattributed.setOwnerId(USER.userId());
            unattributed.setTenantId(null);
            unattributed.setScene("general");
            unattributed.setStatus("ACTIVE");
            Mockito.when(mapper.selectOne(Mockito.any())).thenReturn(unattributed);
            IllegalArgumentException legacy = assertThrows(IllegalArgumentException.class,
                    () -> svc.requireOwnedSession("u-d79-normal", "sess-legacy"),
                    "未归属历史会话必须 fail-closed 拒绝（DEF-02 禁默认放行）");
            assertEquals(absent.getMessage(), legacy.getMessage(),
                    "「未归属」与「不存在」文案必须逐字相同（不泄露归属事实）");

            assertEquals(absent.getMessage(), denied.getMessage(),
                    "两种失败文案必须逐字相同（不泄露资源是否存在）");
            ChatSessionPO mine = new ChatSessionPO();
            mine.setSessionId("sess-mine");
            mine.setOwnerId("u-d79-normal");
            mine.setTenantId(USER.tenantId());
            mine.setScene("general");
            mine.setStatus("ACTIVE");
            Mockito.when(mapper.selectOne(Mockito.any())).thenReturn(mine);
            org.junit.jupiter.api.Assertions.assertDoesNotThrow(
                    () -> svc.requireOwnedSession("u-d79-normal", "sess-mine"),
                    "自有会话必须放行（否则本族其它臂的拒绝断言会退化为恒真）");

            // 伪造 owner 入参：可信身份存在时，owner 参数不得指定他人
            IllegalArgumentException mismatch = assertThrows(IllegalArgumentException.class,
                    () -> svc.requireOwnedSession("u-d79-other", "sess-mine"),
                    "入参 owner 与可信 userId 不一致必须拒（DEF-02 的伪造面）");
            assertTrue(mismatch.getMessage().contains(ChatHistoryService.REASON_OWNER_MISMATCH),
                    "必须给出稳定码，实=" + mismatch.getMessage());
        } finally {
            AuthContextHolder.clear();
        }

        // 结构锁：会话面每条读 SQL 都必须带租户条件（禁「仅凭 userId／sessionId 查询」）
        String service = SecurityScan.sourceOf("ChatHistoryService");
        int tenantConditions = 0;
        for (String marker : List.of("ChatSessionPO::getTenantId", "HistoryMessagePO::getTenantId")) {
            int from = 0;
            while (true) {
                int at = service.indexOf(marker, from);
                if (at < 0) {
                    break;
                }
                tenantConditions++;
                from = at + marker.length();
            }
        }
        assertTrue(tenantConditions >= 5,
                "会话/消息两侧的 MyBatis 条件里至少 5 处租户判据（单行读、分页、消息分页、"
                        + "上下文窗口、前置取号），实测=" + tenantConditions);
        String sessionMapper = SecurityScan.sourceOf("ChatSessionMapper");
        assertTrue(sessionMapper.contains("AND tenant_id = #{tenantId}"),
                "父行锁 SQL 必须带租户条件，实=" + sessionMapper.substring(0, Math.min(400, sessionMapper.length())));
        String messageMapper = SecurityScan.sourceOf("HistoryMessageMapper");
        assertTrue(messageMapper.contains("AND tenant_id = #{tenantId}"),
                "取号 SQL 必须带租户条件（DEF-02 位点清单第 5 项）");
    }

    // ------------------------------------------------------------------
    // AM-09 跨部门与越权文档
    // ------------------------------------------------------------------

    @Test
    @Order(9)
    @DisplayName("AM-09 跨部门／越权文档：一律 AUTH_FORBIDDEN 且文案不区分轴")
    void crossDepartmentIsDenied() {
        AccessGuard guard = new AccessGuard(POLICY);
        try {
            AuthContextHolder.restore(USER);
            guard.requireDocumentVisible("t-d79-a", "d-d79-a", "DEV-D79-A");
            RetrievalException crossDept = assertThrows(RetrievalException.class,
                    () -> guard.requireDocumentVisible("t-d79-a", "d-d79-b", "DEV-D79-A"),
                    "同租户跨部门必须拒");
            assertEquals("AUTH_FORBIDDEN", crossDept.getErrorCode());
            assertEquals(ResultCode.PARAM_INVALID, crossDept.getResultCode(),
                    "拒绝必须走既有 4001 业务码（不新增 ResultCode、不改全局异常处理器）");
            RetrievalException crossDevice = assertThrows(RetrievalException.class,
                    () -> guard.requireDocumentVisible("t-d79-a", "d-d79-a", "DEV-D79-Z"));
            assertEquals("AUTH_FORBIDDEN", crossDevice.getErrorCode());
            assertEquals(crossDept.getMessage(), crossDevice.getMessage(),
                    "部门越权与设备越权文案必须同型（区分即侧信道）");
            RetrievalException crossTenant = assertThrows(RetrievalException.class,
                    () -> guard.requireDocumentVisible("t-d79-b", "d-d79-b", "DEV-D79-C"));
            assertEquals("AUTH_FORBIDDEN", crossTenant.getErrorCode());
        } finally {
            AuthContextHolder.clear();
        }
    }

    // ------------------------------------------------------------------
    // AM-10 设备面权威位置
    // ------------------------------------------------------------------

    @Test
    @Order(10)
    @DisplayName("AM-10 设备面：可见域权威唯一在工具面适配器，REST 对话面不自建第二套判据")
    void deviceScopeAuthorityIsSingleSourced() {
        Set<GuardToken> adapter = SecurityScan.classTokens("SessionScopedEquipmentAdapter");
        assertTrue(adapter.contains(GuardToken.SCOPE),
                "设备可见域的唯一权威必须在 SessionScopedEquipmentAdapter（消费 PermissionScope），实=" + adapter);
        String dto = SecurityScan.sourceOf("ChatRequest");
        assertFalse(dto.contains("deviceId"),
                "REST 对话入参不含 deviceId（设备标识由对话内容抽取）——"
                        + "在控制器臆造设备校验点会造出永不生效的假门禁");
        assertFalse(SecurityScan.classTokens("EquipmentChatController").contains(GuardToken.SCOPE),
                "设备面控制器不得自建第二套设备判据");
        String svc = SecurityScan.sourceOf("EquipmentChatService");
        assertTrue(svc.contains("requireOwnedSession"),
                "设备面对话链路的既有防线是会话归属校验，必须保持在位");
        assertTrue(SecurityScan.classTokens("SessionDerivedEquipmentAdapter").contains(GuardToken.CTX),
                "会话派生设备适配器必须从服务端上下文取身份，不接受客户端设备自证");
    }

    // ------------------------------------------------------------------
    // AM-11 工单面
    // ------------------------------------------------------------------

    @Test
    @Order(11)
    @DisplayName("AM-11 工单面：三端点全 ADMIN，租户维度来自主体而非请求参数")
    void ticketFaceIsAdminBound() {
        for (String key : List.of("POST /api/v1/ticket-drafts/{draftId}/approval",
                "GET /api/v1/ticket-drafts/{draftId}/approval",
                "GET /api/v1/ticket-drafts/{draftId}/audit-trail")) {
            Endpoint e = find(key);
            assertTrue(e.tokens().contains(GuardToken.ADMIN),
                    "工单面必须 ADMIN，实=" + e.tokens() + " via=" + e.viaHelper() + " @ " + key);
        }
        String src = SecurityScan.sourceOf("TicketApprovalController");
        assertTrue(src.contains("actor.tenantId()"),
                "工单查询维度必须取服务端主体的租户号");
        assertTrue(src.contains("ObjectProvider<AccessGuard>"),
                "工单面沿用 ObjectProvider 形制（关闭态 bean 缺席＝零差异），不得改硬依赖");
        assertFalse(src.contains("getTenantId()") && !src.contains("actor.tenantId()"),
                "客户端租户参数不得参与工单判定");
        String detail = SecurityScan.sourceOf("TicketDetailView");
        assertTrue(detail.contains("tenantId") && detail.contains("deptId"),
                "工单详情视图必须携带租户与部门轴（跨租户投影的证据面）");
    }

    // ------------------------------------------------------------------
    // AM-12 工具面身份跨线程
    // ------------------------------------------------------------------

    @Test
    @Order(12)
    @DisplayName("AM-12 工具面：身份快照由服务端构造并跨线程传递，字段集封闭且零凭据")
    void toolFaceCarriesServerSideIdentity() {
        Set<GuardToken> svcTokens = SecurityScan.classTokens("ToolInvokeService");
        assertTrue(svcTokens.contains(GuardToken.CTX) && svcTokens.contains(GuardToken.ADMIN),
                "ToolInvokeService 必须同时持有上下文快照与管理员闸判据，实=" + svcTokens);
        String svc = SecurityScan.sourceOf("ToolInvokeService");
        String ctx = SecurityScan.sourceOf("ToolCallContext");
        for (String field : List.of("traceId", "actorUserId", "tenantId", "role",
                "scopeSnapshot", "requestId", "startedAt")) {
            assertTrue(ctx.contains(field), "ToolCallContext 在册字段缺失：" + field);
        }
        assertFalse(ctx.toLowerCase().contains("token"),
                "工具面上下文不得携带凭据原文（身份只能是已解析的主体快照）");
        assertTrue(ctx.contains("snapshot()") || svc.contains("snapshot()")
                        || SecurityScan.sourceOf("AuthContextHolder").contains("public static AuthContext snapshot()"),
                "跨线程身份传递必须有 snapshot 侧 API 在册");
        assertTrue(svc.contains("restore("),
                "跨线程身份传递必须成对使用 restore（在册 F08 语义），实判据=" + svc);
    }

    // ------------------------------------------------------------------
    // AM-13 管理员边界＋产证据件
    // ------------------------------------------------------------------

    @Test
    @Order(13)
    @DisplayName("AM-13 管理员边界：ADMIN 不 bypass 租户；产 permission-matrix.md")
    void adminBoundaryAndMatrixEvidence() throws IOException {
        AccessGuard guard = new AccessGuard(POLICY);
        try {
            AuthContextHolder.restore(ADMIN);
            assertEquals("u-d79-admin", guard.requireAdmin().userId(), "ADMIN 必须通过 requireAdmin");
            guard.requireDocumentVisible("t-d79-a", "d-d79-any", "DEV-D79-ANY");
            RetrievalException crossTenant = assertThrows(RetrievalException.class,
                    () -> guard.requireDocumentVisible("t-d79-b", "d-d79-b", "DEV-D79-C"),
                    "ADMIN 跨租户必须拒（H7：ADMIN 只在租户内 bypass 部门/设备）");
            assertEquals("AUTH_FORBIDDEN", crossTenant.getErrorCode());
        } finally {
            AuthContextHolder.clear();
        }

        try {
            AuthContextHolder.restore(USER);
            RetrievalException elevated = assertThrows(RetrievalException.class, guard::requireAdmin,
                    "USER 调 requireAdmin 必须拒（防提权）");
            assertEquals("AUTH_FORBIDDEN", elevated.getErrorCode());
            assertEquals("该操作仅限管理员", elevated.getMessage());
        } finally {
            AuthContextHolder.clear();
        }

        RetrievalException noContext = assertThrows(RetrievalException.class, guard::require,
                "无上下文直调必须 fail-closed（不得因过滤器未参与而放行）");
        assertEquals("AUTH_CONTEXT_MISSING", noContext.getErrorCode());

        Path target = SecurityScan.evidenceDir().resolve("permission-matrix.md");
        SecurityScan.writeAndReadBack(target, renderMatrix());
        assertTrue(Files.exists(target), "权限矩阵证据件必须落盘：" + target);
    }

    // ------------------------------------------------------------------
    // 证据件渲染
    // ------------------------------------------------------------------

    private String renderMatrix() {
        Map<String, String> modeByKey = new LinkedHashMap<>();
        for (String[] row : REGISTRY) {
            modeByKey.put(row[0], row[3]);
        }
        List<String> faces = new ArrayList<>();
        for (String[] row : REGISTRY) {
            if (!faces.contains(row[1])) {
                faces.add(row[1]);
            }
        }
        StringBuilder sb = new StringBuilder();
        sb.append("# D79 权限矩阵（现扫生成，非手写）\n\n");
        sb.append("- 批次：").append(SecurityScan.batchId()).append("\n");
        sb.append("- 生成件：`AccessControlMatrixTest#AM-13`（判据＝对 `src/main/java` 的端点与门禁字面量现扫）\n");
        sb.append("- 统计口径：main 侧 .java ").append(SecurityScan.mainFileCount())
                .append(" 件；控制器端点 ").append(ENDPOINTS.size()).append(" 枚；在册登记 ")
                .append(REGISTRY.length).append(" 行\n");
        // 计件现算（R2 修正：此处曾硬编码 11，与 AM-01 的在册 12 件分叉）
        long accessCount = LayerModel.scanMainSource().stream()
                .filter(u -> u.packageName().equals(LayerModel.PACKAGE_ROOT + ".access"))
                .count();
        sb.append("- 鉴权体系：自研单套（`com.zl.d79.access` 共 ").append(accessCount)
                .append(" 件，与 AM-01 在册集合同源现算）；全仓 Spring Security 形制命中 0（AM-01）\n");
        sb.append("- 承担方式图例：`CTRL`＝控制器面门禁（直接或经类内私有门禁件一跳）；`SVC`＝服务层承载；")
                .append("`SVC2`＝两跳以上落到权限谓词；`FLT`＝仅身份闸无资源域判定；`PUB`＝设计豁免公开面\n\n");

        sb.append("## 一、汇总\n\n");
        sb.append("| 承担方式 | 端点枚数 | 含义 |\n| --- | --- | --- |\n");
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String[] row : REGISTRY) {
            counts.merge(row[3], 1, Integer::sum);
        }
        Map<String, String> note = new LinkedHashMap<>();
        note.put("SVC", "入口无判据，由注入的服务承载件判定（承载件判据由 AM-05 双向核验）");
        note.put("CTRL", "门禁在 HTTP 入口即生效，拒绝码由 AccessGuard 统一给出");
        note.put("SVC2", "经编排件多跳才落到权限谓词，面最薄（登记 DEF-05）");
        note.put("FLT", "仅 AuthContextFilter 身份闸，无资源域判定（登记 DEF-06）");
        note.put("PUB", "健康检查，设计豁免（无数据面）");
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            sb.append("| `").append(e.getKey()).append("` | ").append(e.getValue())
                    .append(" | ").append(note.getOrDefault(e.getKey(), "-")).append(" |\n");
        }

        sb.append("\n## 二、五面入口明细\n\n");
        for (String face : faces) {
            int size = 0;
            for (String[] row : REGISTRY) {
                if (row[1].equals(face)) {
                    size++;
                }
            }
            sb.append("### 面：").append(face).append("（").append(size).append(" 枚）\n\n");
            sb.append("| 端点 | 动作 | 承担方式 | Java 方法 | 控制器面判据 | 承载件 |\n");
            sb.append("| --- | --- | --- | --- | --- | --- |\n");
            for (String[] row : REGISTRY) {
                if (!row[1].equals(face)) {
                    continue;
                }
                Endpoint e = find(row[0]);
                String tokens = e.tokens().isEmpty() ? "—"
                        : (e.viaHelper().isEmpty() ? e.tokens().toString()
                        : e.tokens() + "（经 " + e.viaHelper() + "()）");
                sb.append("| `").append(row[0]).append("` | ").append(row[2])
                        .append(" | `").append(row[3]).append("` | `").append(e.method())
                        .append("` | ").append(tokens).append(" | ").append(row[4]).append(" |\n");
            }
            sb.append("\n");
        }

        sb.append("## 三、行级代数（唯一权威，三轨共用）\n\n");
        sb.append("`PermissionScope(tenantId, deptIds, deviceIds, admin).allows(行租户, 行部门, 行设备)`：\n\n");
        sb.append("1. 行租户为 null 或不等于主体租户 → 拒；**ADMIN 亦不豁免**（H7 租户硬边界）。\n");
        sb.append("2. `admin=true` → 租户内放行（bypass 部门与设备，由 admin 位表达，不靠塞哨兵）。\n");
        sb.append("3. 行部门为 null 或不在 `deptIds` → 拒；USER 的 `deptIds` 恒含哨兵 `")
                .append(AccessPolicyService.SENTINEL).append("`（哨兵必须显式打标签，null＝权限空间外）。\n");
        sb.append("4. 行设备为 null 或不在 `deviceIds` → 拒；USER 的 `deviceIds` 恒含哨兵。\n\n");
        sb.append("三轨等价纪律：关键词路（内存 `allows`）、向量路（`vectorFilter` 下推）、")
                .append("文档级（`requireDocumentVisible`）必须共用本代数；")
                .append("向量路结构由 AM-03 锁定为「顶层 AND＋两个 Group 包裹的 OR＋设备段 in 值不嵌套」，")
                .append("这是防止 OR 优先级丢失导致跨租户泄漏的唯一机器证据。\n");

        sb.append("\n## 四、拒绝面契约\n\n");
        sb.append("| 通道 | 触发 | 机器码 | HTTP 表现 |\n| --- | --- | --- | --- |\n");
        sb.append("| REST（含业务码） | 身份缺失 | `AUTH_CONTEXT_MISSING` | 200＋`Result.fail(4001,…)` |\n");
        sb.append("| REST | 越权（租户/部门/设备/非 ADMIN） | `AUTH_FORBIDDEN` | 200＋4001，文案不区分轴 |\n");
        sb.append("| Filter（REST 面） | 凭据缺失/非法/未命中/禁用/过期/存储不可达 | ")
                .append("`AUTH_REQUIRED`／`AUTH_FORMAT_INVALID`／`AUTH_INVALID`／`AUTH_DISABLED`／`AUTH_EXPIRED`／`AUTH_STORE_UNAVAILABLE` | 200＋4001 |\n");
        sb.append("| Filter（MCP 面） | 同上拒绝 | 同上＋JSON-RPC `code=-32001` | DISABLED→403、STORE_UNAVAILABLE→503、余→401 |\n\n");

        // R2 修正：本段曾停留 R1 口径（称「保持默认 false」「会话面无租户轴需 DDL 授权」），
        // 与 DEF-01/02 已落地事实直接矛盾；改为按 R2 现扫事实书写。
        sb.append("## 五、R2 整改落点与残留缺口\n\n");
        sb.append("- **DEF-01（P0，已闭合）**：主配置默认值翻为 `enabled: ${APP_ACCESS_ENABLED:true}`，")
                .append("并新增不受该开关条件化的 `access/AccessAssemblyGuard`（R2-01 强制档未启用拒启动／")
                .append("R2-02 强制档仍开 dev 身份拒启动／R2-03 enabled=true 但 AccessGuard bean 缺席拒启动／")
                .append("R2-04 非强制档关闭仅 WARN）。真实容器取证：`profile=prod`＋`--app.access.enabled=false` 启动失败且异常链含 R2-01；")
                .append("默认档不设任何键时 `app.access.enabled` 解析为 true 且 `AccessGuard` bean 实装配（`r2-boot-http-evidence.md`）。\n");
        sb.append("- **DEF-02（P0，已闭合）**：`chat_session`／`chat_message` 增 `tenant_id`＋`dept_id`（varchar(64) 可空）")
                .append("与两枚租户索引；`requireOwnedSession`／`getContextWindow`／`pageSessions`／`pageMessages`／")
                .append("`lockSessionForUpdate`／`selectMaxSequence` 全部带可信租户条件，并在行内做租户交叉核对；")
                .append("语义为「NULL＝未归属＝读取一律拒绝」，不做 NOT NULL 收紧。真实库已执行迁移（行数 2604／5168 不变，归属列仍全 NULL）。\n");
        sb.append("- **DEF-03（P1，已闭合）**：删除 `HistoryProperties.defaultOwner` 与 `default-owner` 键；")
                .append("开发身份改由独立开关 `app.ai.history.dev-user-enabled`（主配置字面 false）控制，")
                .append("无可信身份直接 `AUTH_REQUIRED`；开启态租户/部门取服务端常量，不接受请求侧值。\n");
        sb.append("- **DEF-04（P1，已闭合）**：`KnowledgeChatOrchestrator` 的 `chat()`／`stream()` 改调 ")
                .append("`search(userMessage, scope.predicate())`，谓词在评分/排序/截断之前生效；")
                .append("归因判定复用工具轨同一 `KnowledgeDocumentAttributionReader`＋`AccessPolicyService#canReadDocument`，")
                .append("不另造第二套。与工具轨的有意差异：chat 轨在归属端口缺席时拒全部候选（工具轨 port==null 属在册 fixture 放行档），")
                .append("因为会话面默认无工具域 bean，放行等于把未归属文档送进模型上下文。\n");
        sb.append("- **DEF-05（P1，已闭合）**：`RagController#answer`／`HybridRagController#answer`／")
                .append("`TwoKnowledgeRetrievalController#search` 三枚入口补 `guard.require()`（表中记为 `[REQ]`，")
                .append("承担方式由 `SVC2` 升为 `CTRL`），下游 `vectorFilterOp`／`scopeFor` 谓词全部保留（纵深而非替代）。\n");
        sb.append("- **DEF-06（P2，已定性并落授权）**：提示词读面 4 枚＝`GLOBAL_CONFIG`（表无租户列，读面不适用行级过滤，")
                .append("但已取消匿名可读）；工具目录 2 枚＝`GLOBAL_CAPABILITY`；`GET /api/v1/embeddings/model`＝")
                .append("`GLOBAL_OPS_METADATA`（原「非租户私有资产」结论不变，不再匿名可读）。\n");
        sb.append("- **残留缺口**（逐条含证据、处置与是否需授权，见 defect-register.md）：DEF-11 历史 2604 行无法可靠归属（P1 OPEN）；")
                .append("DEF-12 `prompt_template` 无租户列致提示词正文跨租户可读（P2 OPEN）；DEF-13 默认启用的可用性反转与凭据发放策略（P1 OPEN）；")
                .append("DEF-14 `d79_admin_audit` 实测不存在，拒绝事件不可持久化审计（P2 OPEN）；DEF-15 本代自抓并已修的取证形制缺陷（P1 CLOSED）。\n");
        return sb.toString();
    }

    // ------------------------------------------------------------------
    // 辅助
    // ------------------------------------------------------------------

    private static ChatSessionMapper stubMapper;

    private static ChatHistoryService historyService() {
        if (stubMapper == null) {
            stubMapper = Mockito.mock(ChatSessionMapper.class);
        }
        return new ChatHistoryService(stubMapper, Mockito.mock(HistoryMessageMapper.class),
                new HistoryProperties());
    }

    private static Endpoint find(String key) {
        for (Endpoint e : ENDPOINTS) {
            if (e.key().equals(key)) {
                return e;
            }
        }
        throw new AssertionError("在册端点未扫到：" + key + "（端点解析或路径拼接已变，须先核对扫描器）");
    }

    private static String pasteable(List<String> keys) {
        StringBuilder sb = new StringBuilder();
        for (String k : keys) {
            sb.append("            {\"").append(k).append("\", \"待填业务面\", \"待填动作\", \"待填承担方式\", \"-\"},\n");
        }
        return sb.toString();
    }

    private static void collectOrParents(Filter.Operand node, String parentType, List<String> out) {
        if (node instanceof Filter.Group g) {
            // OR 的父节点是 Group 正是「已加括号」的机器证据，必须继续下钻
            collectOrParents(g.content(), "GROUP", out);
            return;
        }
        if (!(node instanceof Filter.Expression e)) {
            return;
        }
        if (e.type() == Filter.ExpressionType.OR) {
            out.add(String.valueOf(parentType));
        }
        collectOrParents(e.left(), e.type().name(), out);
        collectOrParents(e.right(), e.type().name(), out);
    }

    private static void collectGroups(Filter.Operand node, List<String> out) {
        if (node instanceof Filter.Group g) {
            out.add("GROUP(" + g.content().type() + ")");
            collectGroups(g.content(), out);
            return;
        }
        if (node instanceof Filter.Expression e) {
            collectGroups(e.left(), out);
            collectGroups(e.right(), out);
        }
    }

    private static Filter.Expression firstOrUnder(Filter.Operand node, String column) {
        if (node instanceof Filter.Group g) {
            return firstOrUnder(g.content(), column);
        }
        if (node instanceof Filter.Expression e) {
            if (e.type() == Filter.ExpressionType.OR && containsColumn(e, column)) {
                return e;
            }
            Filter.Expression left = firstOrUnder(e.left(), column);
            return left != null ? left : firstOrUnder(e.right(), column);
        }
        return null;
    }

    private static boolean containsColumn(Filter.Operand node, String column) {
        if (node instanceof Filter.Key k) {
            return column.equals(k.key());
        }
        if (node instanceof Filter.Group g) {
            return containsColumn(g.content(), column);
        }
        if (node instanceof Filter.Expression e) {
            return containsColumn(e.left(), column) || containsColumn(e.right(), column);
        }
        return false;
    }

    /** 取 IN 节点右操作数的实际列表（识别在册「嵌套数组」缺陷是否复发）。 */
    private static Object inOperandList(Filter.Expression orNode) {
        assertNotNull(orNode, "未找到设备 OR 子树（表达式结构已变，须先核对在册代数）");
        for (Filter.Operand side : List.of(orNode.left(), orNode.right())) {
            if (side instanceof Filter.Expression e
                    && e.type() == Filter.ExpressionType.IN
                    && e.right() instanceof Filter.Value v) {
                return v.value();
            }
        }
        throw new AssertionError("设备 OR 子树内未出现 IN 节点，实=" + orNode);
    }
}
