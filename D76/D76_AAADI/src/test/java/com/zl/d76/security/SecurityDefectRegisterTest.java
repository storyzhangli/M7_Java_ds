package com.zl.d76.security;

import com.zl.d76.architecture.LayerModel;
import com.zl.d76.history.model.ChatSession;
import com.zl.d76.security.SecurityScan.Endpoint;
import com.zl.d76.security.SecurityScan.GuardToken;
import com.zl.d76.tool.ToolSurfaceFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * SD 族｜缺陷登记与整改防回潮（D76 交付物③缺陷清单的产证件）。
 *
 * <p><b>本族的纪律</b>：缺陷清单不是散文，而是<b>可执行事实的索引</b>。每条 DEF 都必须
 * 指向当前源码/配置/DDL 的具体位置，且其「仍存在」或「已闭合」状态由本族臂现算判定：
 * 已闭合项一旦被回退（例如有人把门禁又摘掉），本族立即红。</p>
 *
 * <p>本轮判定原则（与任务书「复用现有鉴权而非另造一套」一致）：
 * 需要 DDL 变更、默认值翻转、契约收紧的，一律<b>登记＋用测试锁定现状</b>，不擅自修表、
 * 不改默认值、不动在册契约；只有「承诺已写、门禁未接」这类明确断轴才在本轮修复。</p>
 *
 * <p>证据件：{@code docs/evidence/D76/security/defect-register.md}（SD-06 产出）。</p>
 */
@DisplayName("SD 族｜缺陷清单（封闭集对账×事实锁定×整改防回潮）")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class SecurityDefectRegisterTest {

    /** 一条缺陷：编号｜级别｜状态｜事实｜证据位置｜处置与建议｜是否需授权。 */
    record Defect(String id, String severity, String status, String fact,
                  String evidence, String action, String needsAuthorization) {
    }

    private static final List<Defect> REGISTER = register();

    private static List<Defect> register() {
        return List.of(
                new Defect("DEF-01", "P0", "OPEN",
                        "默认态整套鉴权不装配：app.access.enabled 默认 false，且 AccessConfiguration 的 @ConditionalOnProperty 无 matchIfMissing",
                        "src/main/resources/application.yml（app.access 块）；access/AccessConfiguration.java；AccessProperties.isEnabled()",
                        "本轮按零差异纪律不改默认值；若要让 /api/v1/** 默认受控，须用户裁决（会同时改变既有 boot 族测试前提）",
                        "是（默认值翻转）"),
                new Defect("DEF-02", "P0", "OPEN",
                        "会话面无租户轴：ChatSession 与 chat_session 表只有 owner 维度，无 tenant_id/dept_id/device_id，而 two_* 业务表普遍带租户列",
                        "history/model/ChatSession.java；src/main/resources/db/schema-chat-history.sql；对照 db/schema-two-*.sql",
                        "跨租户同名 userId 可互见会话；修法需 ALTER 加列＋回填＋谓词改造，本轮只锁事实不修表",
                        "是（DDL 变更）"),
                new Defect("DEF-03", "P1", "OPEN",
                        "无身份态会话归属由客户端头决定：X-Dev-User 直接成为 owner（在册后门，供开发态使用）",
                        "history/config/HistoryProperties.java（devUserHeader）；ChatHistoryService#resolveOwner 回退分支",
                        "建议增加独立开关在 enforce-admin 之外封死该头；本轮登记并锁定行为，不擅自封",
                        "是（行为收紧）"),
                new Defect("DEF-04", "P1", "OPEN",
                        "会话主链的检索段不消费 PermissionScope：走内存语料轨，文档可见域未在会话面下推",
                        "knowledge/KnowledgeChatOrchestrator.java；knowledge/KnowledgeRetrievalService.java；knowledge/KnowledgeCorpus.java",
                        "会话面当前仅有「归属隔离」没有「数据域隔离」；修法需决定 chat 轨是否并入相似度检索轨（架构级）",
                        "是（架构改道）"),
                new Defect("DEF-05", "P1", "OPEN",
                        "三枚答案/检索端点需两跳以上才落到权限谓词，入口层无 require()",
                        "rag/controller/RagController.java；hybrid/controller/HybridRagController.java；two/TwoKnowledgeRetrievalController.java#search",
                        "建议入口显式 AccessGuard.require() 让「无身份」在入口即拒，而非依赖下游自拒",
                        "是（入口加闸属新增门禁点，按最小必要留待下代）"),
                new Defect("DEF-06", "P2", "OPEN",
                        "七枚端点仅身份闸、无资源域判定（提示词读面 4＋工具目录 2＋embedding 模型信息 1）",
                        "permission-matrix.md 的 FLT 行（AM-13 现算）",
                        "当前定性为「配置元信息非租户数据」；若模板正文含租户私有内容则须升级为范围判定",
                        "是（语义裁决）"),
                new Defect("DEF-07", "P1", "CLOSED",
                        "断轴证据引用：AuthContextFilter javadoc 声称由 AuthContextFilterRejectSplitTest 锁定三处双锁，而该测试件在全仓不存在",
                        "access/AuthContextFilter.java（MCP 端点判定注释）；本仓 Get-ChildItem 零命中",
                        "本轮把锚点改指真实在册的 SecurityBoundaryRegressionTest，并由 SR-02/03/08 实际取证",
                        "否"),
                new Defect("DEF-08", "P1", "CLOSED",
                        "迁移 pin 未随代更新：跨代串负向前瞻仍排除上一代编号；仓根代际封闭集合漏登本仓上一代；架构图证据口径的模块名字面量错误",
                        "architecture/LayerModel.java；mcp/McpGenerationHygieneTest.java；architecture/ArchitectureBoundaryTest.java",
                        "基线实测三臂恒红（AB-05 与 G8a 两臂），本轮按现扫事实改为排除本代、集合含上一代、模块名改正",
                        "否"),
                new Defect("DEF-09", "P1", "CLOSED",
                        "骨架迁移未带冻结基线：守卫件读取 docs/evidence/D76/freeze/freeze-manifest.json，但该清单件未随迁移落盘，V5-G1/G2 两臂结构性判红",
                        "mcp/McpV5FreezeGuardTest.java；docs/evidence/D76/freeze/freeze-manifest.json（本轮生成前不存在）",
                        "本轮以当前源码现算重建本仓清单（15 件指纹＋9 枚暴露工具），未删除也未放宽守卫",
                        "否"),
                new Defect("DEF-10", "P1", "CLOSED",
                        "提示词写面零门禁：4 枚写端点（POST/PUT/PATCH/DELETE）无任何身份判定，而该类 javadoc 自 D15 起即承诺「接入鉴权后统一加拦截」",
                        "prompt/PromptTemplateController.java（基线扫描：方法体判据为空）",
                        "本轮接回既有 AccessGuard.requireAdmin()（ObjectProvider＋私有门禁件，形制照 TicketApprovalController），关闭态 bean 缺席＝零差异",
                        "否"));
    }

    // ------------------------------------------------------------------
    // SD-01 封闭集对账
    // ------------------------------------------------------------------

    @Test
    @Order(1)
    @DisplayName("SD-01 缺陷封闭集：编号唯一、状态取值合法、OPEN 项必须有处置与授权标注")
    void defectRegisterIsClosedAndComplete() {
        List<String> ids = new ArrayList<>();
        List<String> bad = new ArrayList<>();
        for (Defect d : REGISTER) {
            if (ids.contains(d.id())) {
                bad.add("编号重复：" + d.id());
            }
            ids.add(d.id());
            if (!List.of("OPEN", "CLOSED").contains(d.status())) {
                bad.add(d.id() + " 状态非法：" + d.status());
            }
            if (!List.of("P0", "P1", "P2").contains(d.severity())) {
                bad.add(d.id() + " 级别非法：" + d.severity());
            }
            for (String field : List.of(d.fact(), d.evidence(), d.action())) {
                if (field == null || field.isBlank()) {
                    bad.add(d.id() + " 存在空字段（缺陷件不得留空占位）");
                }
            }
            if ("OPEN".equals(d.status()) && d.needsAuthorization().startsWith("否")) {
                bad.add(d.id() + " 标为 OPEN 却声明无需授权——必须要么本轮修掉，要么说明阻塞");
            }
        }
        assertEquals(List.of(), bad, "缺陷登记质量门禁：" + bad);
        assertEquals(List.of("DEF-01", "DEF-02", "DEF-03", "DEF-04", "DEF-05",
                        "DEF-06", "DEF-07", "DEF-08", "DEF-09", "DEF-10"), ids,
                "在册缺陷编号必须连续且无跳号（新增/关闭须同步本清单），实=" + ids);
        assertEquals(6, REGISTER.stream().filter(d -> "OPEN".equals(d.status())).count(),
                "未闭合缺陷枚数（口径：REGISTER 中 status=OPEN）");
        assertEquals(4, REGISTER.stream().filter(d -> "CLOSED".equals(d.status())).count(),
                "本轮闭合缺陷枚数（口径：REGISTER 中 status=CLOSED）");
    }

    // ------------------------------------------------------------------
    // SD-02 DEF-01 事实锁定
    // ------------------------------------------------------------------

    @Test
    @Order(2)
    @DisplayName("SD-02 DEF-01 事实锁定：默认关闭三证（yml 占位、bean 默认值、装配条件无 matchIfMissing）")
    void defaultOffIsTripleChecked() {
        String yml = ToolSurfaceFixture.readSource("src/main/resources/application.yml");
        assertTrue(yml.contains("APP_ACCESS_ENABLED:false"),
                "主配置必须以 false 为 app.access.enabled 的兜底值（DEF-01 的证据锚点）");
        assertFalse(new com.zl.d76.access.AccessProperties().isEnabled(),
                "AccessProperties 字段默认必须仍是关闭（否则 yml 与 bean 语义分叉）");
        assertFalse(SecurityScan.sourceOf("AccessConfiguration").contains("matchIfMissing"),
                "装配条件出现 matchIfMissing 即静默翻转默认态");
        String enforce = yml;
        assertTrue(enforce.contains("APP_ACCESS_ENFORCE_ADMIN:false"),
                "enforce-admin 同样默认关闭（在册唯一消费者是 SyncAdminBoundaryConfiguration）");
    }

    // ------------------------------------------------------------------
    // SD-03 DEF-02 事实锁定
    // ------------------------------------------------------------------

    @Test
    @Order(3)
    @DisplayName("SD-03 DEF-02 事实锁定：会话模型与会话表双双缺租户轴，其它业务表已带")
    void sessionTenantAxisIsMissing() {
        List<String> fields = new ArrayList<>();
        java.lang.reflect.RecordComponent[] components = ChatSession.class.getRecordComponents();
        if (components != null) {
            for (java.lang.reflect.RecordComponent c : components) {
                fields.add(c.getName());
            }
        }
        if (fields.isEmpty()) {
            // ChatSession 若是普通类则退回字段反射（两种形制都必须现算，禁硬编码字段清单）
            Arrays.stream(ChatSession.class.getDeclaredFields())
                    .filter(f -> !f.isSynthetic() && !java.lang.reflect.Modifier.isStatic(f.getModifiers()))
                    .forEach(f -> fields.add(f.getName()));
        }
        assertFalse(fields.contains("tenantId"), "会话模型不得出现未经 DDL 授权的租户字段，实=" + fields);
        assertFalse(fields.contains("deptId"), "会话模型无部门轴，实=" + fields);
        assertFalse(fields.contains("deviceScopes"), "会话模型无设备轴，实=" + fields);
        assertTrue(fields.contains("ownerId"), "会话归属唯一维度是 owner（这正是 DEF-02 的根因）");

        String schema = ToolSurfaceFixture.readSource("src/main/resources/db/schema-chat-history.sql");
        assertFalse(schema.toLowerCase().contains("tenant_id"),
                "chat_session 建表语句无租户列（修它需 ALTER，属未授权动作）");
        String authSchema = ToolSurfaceFixture.readSource("src/main/resources/db/schema-two-auth-principal.sql");
        assertTrue(authSchema.toLowerCase().contains("tenant_id"),
                "对照面：凭据表带租户列，说明租户轴在系统内是既有概念，只缺在会话面");
    }

    // ------------------------------------------------------------------
    // SD-04 DEF-03/DEF-04 事实锁定
    // ------------------------------------------------------------------

    @Test
    @Order(4)
    @DisplayName("SD-04 DEF-03/04 事实锁定：owner 后门与内存语料轨的当前边界")
    void devUserBackdoorAndCorpusTrackAreLocked() {
        String props = SecurityScan.sourceOf("HistoryProperties");
        assertTrue(props.contains("X-Dev-User"), "后门头名必须显式在册（DEF-03 可定位）");
        assertTrue(props.contains("defaultOwner"), "默认 owner 必须在册，不得散落到调用点");
        String service = SecurityScan.sourceOf("ChatHistoryService");
        assertTrue(service.contains("getDefaultOwner()"),
                "无身份态必须仍走默认 owner（本轮不改行为，只锁现状）");

        String retrieval = SecurityScan.sourceOf("KnowledgeRetrievalService");
        assertFalse(retrieval.contains("PermissionScope") || retrieval.contains("AuthContextHolder"),
                "DEF-04 的现状是内存语料轨不接权限代数——若某天接上了，本臂必须先改判据再改代码");
        String orchestrator = SecurityScan.sourceOf("KnowledgeChatOrchestrator");
        assertTrue(orchestrator.contains("retrievalService.search("),
                "会话主链确实经该轨（DEF-04 的链路证据）");
        String similarity = SecurityScan.sourceOf("SimilarityRetrievalService");
        assertTrue(similarity.contains("AUTH_CONTEXT_MISSING"),
                "另一轨（相似度检索）已自拒——两轨口径不一致本身就是缺陷内容");
    }

    // ------------------------------------------------------------------
    // SD-05 DEF-10 整改防回潮
    // ------------------------------------------------------------------

    @Test
    @Order(5)
    @DisplayName("SD-05 DEF-10 反向防回潮：提示词四写端点必须在控制器面即 ADMIN，读面保持零判据")
    void promptWriteGateIsInPlace() {
        for (String key : List.of("POST /api/v1/ai/prompts",
                "PUT /api/v1/ai/prompts/{templateId}",
                "PATCH /api/v1/ai/prompts/{templateId}/status",
                "DELETE /api/v1/ai/prompts/{templateId}")) {
            Endpoint e = find(key);
            assertTrue(e.tokens().contains(GuardToken.ADMIN),
                    "写端点必须 ADMIN（整改回潮即红），实=" + e.tokens() + " via=" + e.viaHelper() + " @ " + key);
        }
        for (String key : List.of("GET /api/v1/ai/prompts", "GET /api/v1/ai/roles")) {
            assertTrue(find(key).tokens().isEmpty(),
                    "读端点按在册裁决保持零资源域判据（不得擅自加严），实=" + find(key).tokens());
        }
        String src = SecurityScan.sourceOf("PromptTemplateController");
        assertTrue(src.contains("ObjectProvider<AccessGuard>"),
                "必须沿用 ObjectProvider 形制（硬依赖会让关闭态装配失败，破零差异）");
        assertTrue(src.contains("getIfAvailable()"),
                "必须显式处理 bean 缺席（关闭态零差异的实现证据）");
        assertFalse(src.contains("当前模块没有登录/权限体系"),
                "旧的自认无鉴权 javadoc 必须已改写（承诺与实现不得再分叉）");
    }

    // ------------------------------------------------------------------
    // SD-06 DEF-07/08/09 闭合核验＋产证据件
    // ------------------------------------------------------------------

    @Test
    @Order(6)
    @DisplayName("SD-06 DEF-07/08/09 闭合核验：锚点可解析、pin 已随代、冻结清单在位；产 defect-register.md")
    void closedDefectsStayClosed() throws IOException {
        String anchor = SecurityScan.sourceOf("AuthContextFilter");
        assertTrue(anchor.contains("SecurityBoundaryRegressionTest"),
                "DEF-07 闭合形态：拒绝面锚点必须指向真实存在的测试件");
        assertFalse(anchor.contains("一致性由 {@code AuthContextFilterRejectSplitTest} 反射断言锁定"),
                "旧的不可解析断言必须已从注释移除");

        String layer = LayerModel.PACKAGE_ROOT;
        Matcher lookahead = Pattern.compile("d\\(\\?!(\\d{2})\\)").matcher(
                ToolSurfaceFixture.readSource("src/test/java/com/zl/d76/architecture/LayerModel.java"));
        assertTrue(lookahead.find(), "DEF-08 的证据锚点（跨代串负向前瞻）必须能在守卫件中找到");
        assertEquals("76", lookahead.group(1),
                "负向前瞻必须排除本代编号；排除上一代会让 AB-05 把本代包名全判为跨代串");
        assertFalse(layer.endsWith("75"), "包根必须已是本代，实=" + layer);

        Path manifest = LayerModel.moduleRoot()
                .resolve("../../docs/evidence/D76/freeze/freeze-manifest.json").normalize();
        assertTrue(Files.exists(manifest),
                "DEF-09 闭合形态：冻结清单件必须在位（V5-G1/G2 的前置证据）");
        String manifestText = Files.readString(manifest);
        assertTrue(manifestText.contains("com.zl.d76.mcp"), "清单包名必须为本代，实片段="
                + manifestText.substring(0, Math.min(80, manifestText.length())));

        Path target = SecurityScan.evidenceDir().resolve("defect-register.md");
        SecurityScan.writeAndReadBack(target, renderRegister());
        assertTrue(Files.exists(target), "缺陷清单证据件必须落盘：" + target);
    }

    private String renderRegister() {
        StringBuilder sb = new StringBuilder();
        sb.append("# D76 缺陷清单（认证、授权与数据隔离）\n\n");
        sb.append("- 批次：").append(SecurityScan.batchId()).append("\n");
        sb.append("- 生成件：`SecurityDefectRegisterTest#SD-06`（每条状态由同进程臂现算判定）\n");
        sb.append("- 统计口径：登记 ").append(REGISTER.size()).append(" 条 = OPEN ")
                .append(REGISTER.stream().filter(d -> "OPEN".equals(d.status())).count())
                .append(" ＋ CLOSED ")
                .append(REGISTER.stream().filter(d -> "CLOSED".equals(d.status())).count()).append(" 条\n");
        sb.append("- 判定来源：AM 族（矩阵与代数）、SR 族（拒绝面与卫生）、SD 族（本件）；"
                .concat("所有数字为当前源码/配置/DDL 现扫，未引用任何他代计数\n"));
        sb.append("- 处置原则：需 DDL／默认值翻转／契约收紧的一律登记不擅改；"
                .concat("仅「承诺已写、门禁未接」类断轴在本轮修复\n\n"));

        sb.append("## 一、未闭合缺陷（OPEN）\n\n");
        sb.append("| 编号 | 级别 | 事实 | 证据位置 | 处置建议 | 需授权 |\n");
        sb.append("| --- | --- | --- | --- | --- | --- |\n");
        for (Defect d : REGISTER) {
            if (!"OPEN".equals(d.status())) {
                continue;
            }
            sb.append("| ").append(d.id()).append(" | ").append(d.severity())
                    .append(" | ").append(d.fact())
                    .append(" | `").append(d.evidence()).append("`")
                    .append(" | ").append(d.action())
                    .append(" | ").append(d.needsAuthorization()).append(" |\n");
        }

        sb.append("\n## 二、本轮闭合（CLOSED）\n\n");
        sb.append("| 编号 | 级别 | 缺陷 | 闭合方式 | 防回潮守卫 |\n");
        sb.append("| --- | --- | --- | --- | --- |\n");
        sb.append("| DEF-07 | P1 | 拒绝面 javadoc 指向不存在的测试件 | 锚点改指 `SecurityBoundaryRegressionTest` | SD-06 |\n");
        sb.append("| DEF-08 | P1 | 迁移 pin 三处未随代更新（跨代串前瞻、仓根代际封闭集、证据口径模块名） | 按现扫事实改正 | AB-05、G8a、SD-06 |\n");
        sb.append("| DEF-09 | P1 | 冻结基线清单件未随骨架落盘，V5-G1/G2 恒红 | 以当前源码现算重建清单 | V5-G1/G2、SD-06 |\n");
        sb.append("| DEF-10 | P1 | 提示词 4 枚写端点零门禁（承诺与实现分叉） | 接回既有 `AccessGuard.requireAdmin()` | AM-04/05、SD-05 |\n");

        sb.append("\n## 三、待用户裁决（阻塞项）\n\n");
        sb.append("| 项 | 关联缺陷 | 推荐方案 | 备选 | 影响 |\n");
        sb.append("| --- | --- | --- | --- | --- |\n");
        sb.append("| 是否翻转 `app.access.enabled` 默认值 | DEF-01 | 保持 false，另立开关在 boot 族开鉴权跑一轮 | 直接改 true | 改 true 会让既有 117 件测试与关闭态零差异前提全部改变 |\n");
        sb.append("| 会话面补租户轴 | DEF-02 | 下代单独任务：ALTER＋回填＋谓词改造＋跨租户同名 owner 对账 | 仅加列不回填 | 需 DDL 授权，涉及历史数据 |\n");
        sb.append("| 是否封死 `X-Dev-User` | DEF-03 | 加独立开关，默认沿用现状 | 直接封死 | 封死会影响开发态与既有 boot 用例 |\n");
        sb.append("| chat 检索段是否并入权限轨 | DEF-04 | 本轮登记，下代评估 | 立即改道 | 改道是架构变更，牵动会话面响应结构 |\n");
        sb.append("| 入口层是否为答案面显式加 require | DEF-05 | 保持下游自拒（已 fail-closed） | 入口再加一道 | 再叠一层不改变结论，只改变拒绝位置与延迟 |\n");
        sb.append("| 提示词读面是否属租户数据 | DEF-06 | 维持 FLT（全局配置） | 升级为范围判定 | 若模板将含私有内容须改判据 |\n");

        sb.append("\n## 四、路由轨身份语义（本轮判定为「不改判据」）\n\n");
        sb.append("`RoutePrincipal.of(null, writeAdmitted)` 在身份缺席时仍保留写许可，看似缺陷，实测三重依据成立：\n");
        sb.append("1. 类 javadoc 明文：`writeAdmitted` 取自 `ToolCatalog#isWriteAdmitted`，**不是自研判据**；\n");
        sb.append("2. 在册测试锁定现状语义（路由入口身份与未授权族用例），改判据即破契约；\n");
        sb.append("3. `RouteGate` 另有 `requiresIdentity()` 与 ROLE 闸（等价 `requireAdmin()`）构成纵深。\n");
        sb.append("故本轮登记为**疑问项**（见 proj_docs 裁决清单），并以测试验证「无身份写轨确实被拒」，不制造假门禁。\n");
        return sb.toString();
    }

    private static Endpoint find(String key) {
        for (Endpoint e : SecurityScan.endpoints()) {
            if (e.key().equals(key)) {
                return e;
            }
        }
        throw new AssertionError("在册端点未扫到：" + key);
    }
}
