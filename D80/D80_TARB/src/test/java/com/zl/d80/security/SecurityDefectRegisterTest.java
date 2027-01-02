package com.zl.d80.security;

import com.zl.d80.architecture.LayerModel;
import com.zl.d80.history.model.ChatSession;
import com.zl.d80.security.SecurityScan;
import com.zl.d80.security.SecurityScan.Endpoint;
import com.zl.d80.security.SecurityScan.GuardToken;
import com.zl.d80.tool.ToolSurfaceFixture;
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
 * SD 族｜缺陷登记与整改防回潮（D80 交付物③缺陷清单的产证件）。
 *
 * <p><b>本族的纪律</b>：缺陷清单不是散文，而是<b>可执行事实的索引</b>。每条 DEF 都必须
 * 指向当前源码/配置/DDL 的具体位置，且其「仍存在」或「已闭合」状态由本族臂现算判定：
 * 已闭合项一旦被回退（例如有人把门禁又摘掉），本族立即红。</p>
 *
 * <p>本轮判定原则（与任务书「复用现有鉴权而非另造一套」一致）：
 * 需要 DDL 变更、默认值翻转、契约收紧的，一律<b>登记＋用测试锁定现状</b>，不擅自修表、
 * 不改默认值、不动在册契约；只有「承诺已写、门禁未接」这类明确断轴才在本轮修复。</p>
 *
 * <p>证据件：{@code docs/../security/defect-register.md}（SD-06 产出）。</p>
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
                new Defect("DEF-01", "P0", "CLOSED",
                        "R1 事实：默认态整套鉴权不装配（app.access.enabled 默认 false，装配条件无 matchIfMissing）。R2 整改：主配置默认值翻为 ${APP_ACCESS_ENABLED:true}，并新增不受该开关条件化的 AccessAssemblyGuard（生产档强制启用、开启态下开发身份入口必须关闭、dev-user 与鉴权关闭的组合直接拒启动）",
                        "src/main/resources/application.yml（app.access 块＋三档策略注释）；access/AccessAssemblyGuard.java（R2-01..R2-04）；AccessProperties.getRequiredProfiles()；由 SD-02／SR-04／SecurityRemediationR2Test 的 SR2-01 现算锁定",
                        "默认值翻转属「重新冻结」而非放宽：已同步 ConfigLayeringTest 的 MUST_BE_FALSE／ENV_BOOLEAN_TRUE 集合并在证据写明理由；字段兜底刻意保持 false 以与条件注解「键缺失＝不装配」同语义",
                        "否（用户本轮明确要求生产必须启用）"),
                new Defect("DEF-02", "P0", "CLOSED",
                        "R1 事实：会话面无租户轴（chat_session 只有 owner）。R2 整改：chat_session/chat_message 双表加 tenant_id/dept_id（可空）＋租户复合索引；会话读写、父行锁、取号、分页、上下文窗口、消息分页全部带可信租户条件；PO↔领域双向映射补齐；租户值只承认可信上下文或开发态服务端常量",
                        "history/ChatHistoryService.java（trustedTenant／requireSessionTenant／各读位点条件）；db/schema-chat-history.sql；db/migration/D76-R2-01-chat-session-tenant.sql；由 AM-08／SD-03／SR2-02 锁定",
                        "语义取「NULL＝未归属＝读取一律拒绝」，不做 NOT NULL 收紧（收紧不可逆且会把历史行永久封死）；历史行归属问题另立 DEF-11，本项只关闭「新写入无租户」「读取不校验租户」两个缺陷面",
                        "否（DDL 加列为可空叠加列，用户本轮已授权整改）"),
                new Defect("DEF-03", "P1", "CLOSED",
                        "R1 事实：无身份态会话归属由客户端 X-Dev-User 决定，且缺身份时回退 defaultOwner。R2 整改：删除 defaultOwner 字段与 default-owner 配置键；新增独立开关 app.ai.history.dev-user-enabled（默认 false）；无可信身份即抛带 AUTH_REQUIRED 的拒绝；开启态租户/部门取服务端常量 dev-tenant/dev-dept",
                        "history/config/HistoryProperties.java；ChatHistoryService#currentActor/#resolveOwner/#validateDevUser；application.yml（app.ai.history 块）；AccessAssemblyGuard R2-02（生产禁开）；由 AM-07／SD-04／SR2-03 锁定",
                        "拒绝文案与「会话不存在」同型，不因是否带头而区分（防枚举）；异常沿用既有 4001 通道，未在 access 包外新增异常类型（避免新增层间边）",
                        "否"),
                new Defect("DEF-04", "P1", "CLOSED",
                        "R1 事实：会话主链走内存语料轨且不消费 PermissionScope，未授权语料可进模型上下文与引用。R2 整改：KnowledgeChatOrchestrator 在检索前构造 ScopeFilter（Policy＋AttributionReader），chat/stream 改调带谓词重载；谓词在评分/排序/截断之前生效；归属判定复用工具轨同一 KnowledgeDocumentAttributionReader；被剔除条数入观测面",
                        "knowledge/KnowledgeChatOrchestrator.java（currentScopeFilter／decide／dropped）；KnowledgeRetrievalService#search(String,Predicate)；由 SD-04／SR2-04 与 KnowledgeCorpusPermissionTest 行为臂锁定",
                        "与工具轨的有意差异：chat 轨在归属端口缺席时 fail-closed 拒全部（工具轨 port==null 是在册 fixture 放行档）；理由是会话面默认无端口 Bean（ToolAssemblyConfiguration 受 app.tool.enabled=false 约束），放行等于把 DEF-04 改回原状",
                        "否"),
                new Defect("DEF-05", "P1", "CLOSED",
                        "R1 事实：rag/hybrid/two 三枚答案与检索端点需两跳以上才落到权限谓词，入口层无 require()。R2 整改：三枚入口补 AccessGuard.require()（ObjectProvider＋bean 缺席即拒），下游 vectorFilterOp／scopeFor 判据逐条保留未动",
                        "rag/controller/RagController.java；hybrid/controller/HybridRagController.java；two/TwoKnowledgeRetrievalController.java；权限矩阵对应行 mode 由 SVC2 改 CTRL（AM-05 现算对账）；由 SD-07／SR2-05 锁定",
                        "入口加闸是叠加不是替代：加闸后仍是「入口拒匿名 + 下游拒越权数据域」双层，纵深不减",
                        "否"),
                new Defect("DEF-06", "P2", "CLOSED",
                        "R1 事实：提示词读 4＋工具目录 2＋embedding 模型信息 1 共 7 枚端点仅身份闸、无资源属性定性。R2 整改：显式定性 prompt 读面＝GLOBAL_CONFIG、工具目录＝GLOBAL_CAPABILITY、模型元信息＝GLOBAL_OPS_METADATA，三类均为全局/租户级共享资源⇒不适用行级过滤，但一律补入口 require() 取消匿名可读；并写下 schema 出现租户列⇔读面必须升级判据的防漂移双向锁",
                        "prompt/PromptTemplateController.java（类 javadoc＋requireIdentityForRead）；tool/web/ToolCatalogController.java；knowledge/embedding/EmbeddingController.java；由 SD-05／SD-07／SR2-06 锁定",
                        "结构性缺口的真实边界：GLOBAL_CONFIG 定性的成立前提是 prompt_template 全链零租户列（实测）；一旦内容开始承载租户私有数据，本项结论失效，见 DEF-12",
                        "否"),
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
                        "骨架迁移未带冻结基线：守卫件读取 docs/evidence/D80/freeze/freeze-manifest.json，但该清单件未随迁移落盘，V5-G1/G2 两臂结构性判红",
                        "mcp/McpV5FreezeGuardTest.java；docs/evidence/D80/freeze/freeze-manifest.json（本轮生成前不存在）",
                        "本轮以当前源码现算重建本仓清单（15 件指纹＋9 枚暴露工具），未删除也未放宽守卫",
                        "否"),
                new Defect("DEF-10", "P1", "CLOSED",
                        "提示词写面零门禁：4 枚写端点（POST/PUT/PATCH/DELETE）无任何身份判定，而该类 javadoc 自 D15 起即承诺「接入鉴权后统一加拦截」",
                        "prompt/PromptTemplateController.java（基线扫描：方法体判据为空）",
                        "本轮接回既有 AccessGuard.requireAdmin()（ObjectProvider＋私有门禁件，形制照 TicketApprovalController），关闭态 bean 缺席＝零差异",
                        "否"),
                new Defect("DEF-11", "P1", "OPEN",
                        "历史会话无法可靠归属：真实库 ai_db 的 chat_session 实测 2604 行（owner 分布 ut-default 2488／userA 28／adminT1 24／userB 24／userC 24／dev-user 11／TEST-U-USER-A 4／TEST-U-USER-B 1），而唯一在册的可信归属来源 two_auth_principal 实测 0 行；按 owner 名推断租户无任何在册证据",
                        "docs/temp_docs/D80/r2-probe-D-db-baseline.txt（现算行数与 owner 分布）；db/migration/R2-02-chat-session-backfill.sql 的探测段与对账段",
                        "按用户硬约束「无法可靠确认归属的历史数据不得默认放行」执行 fail-closed：列可空、NULL＝未归属、读取一律拒；回填只承认两类证据（凭据表唯一映射、人工决策登记表 chat_session_tenant_backfill_map）；匿名池 ut-default/dev-user 明确不回填。备选处置（人工登记表逐条归属、或授权一次性清理）待用户裁决",
                        "是（历史数据归属或清理均需另行授权）"),
                new Defect("DEF-12", "P2", "OPEN",
                        "提示词面 GLOBAL_CONFIG 定性的结构性缺口：prompt_template 全链（主表＋版本＋角色绑定）实测无租户列，故本轮只能封匿名枚举，无法做行级隔离——任一带身份的主体都可读到全部模板正文，而正文会进入模型系统提示词",
                        "src/main/resources/db/schema-prompt-template.sql（零租户轴，SD-05 现算对账）；PromptTemplateController 类 javadoc 的定性前提",
                        "本轮不做加列（DDL 未授权，且需先裁决「模板是否允许租户私有化」这一产品语义）；已在 SD-05 落双向防漂移锁：schema 一旦出现租户列而读面未升级判据即红",
                        "是（DDL 变更＋语义裁决）"),
                new Defect("DEF-13", "P1", "OPEN",
                        "默认启用带来的可用性反转：鉴权总开关默认改为 true 后，真实库无在册凭据（two_auth_principal 平时为 0 行），开启态下所有 /api/v1/** 直接 AUTH_REQUIRED／AUTH_INVALID；本机既有依赖 dev 头或关闭态的联调前提被改变",
                        "AccessAssemblyGuard（R2-01/R2-04）；db/migration/R2-03-dev-principal-template.sql；实测在册 17 枚 *BootTest 已全部显式声明 access 取值（14 枚 false ＋ 3 枚 true；R2 前 WorkflowRunBootTest 与 WorkflowStateBootTest 为未显式，继承默认值，本代补为显式 false）；docs/evidence/D80/security/r2-boot-http-evidence.md（SR2-B02 现测：不设任何键时 enabled=true 且匿名 8 枚端点全拒）",
                        "R2 已把三条通道走通并取证：① 应急降级＝显式 APP_ACCESS_ENABLED=false（非强制档仅 WARN，R2-04）；② 真实链路＝R2-03 形制登记 d80-r2-* 合成凭据，SR2-B03 已跑通可信身份正向面与跨租户拒绝面并按前缀清理归零；③ boot 件取值显式化已完成。仍开放部分：日常联调与生产的凭据发放、撤销与降级审批属运维裁决，不在本代擅设",
                        "是（凭据发放策略与生产降级审批需用户／运维裁决）"),
                new Defect("DEF-14", "P2", "OPEN",
                        "拒绝事件不可审计：在册设计的 d80_admin_audit 落库对账在真实库实测表不存在，越权/拒绝仅有应用日志，无持久化审计面（R1 结转 NOT RUN 项，本轮仍未转 PASS）",
                        "r2-probe-D-db-baseline.txt（表存在性探测：two_vector_store／d80_admin_audit 均不存在）；docs/evidence/D80/security/security-test-results.md 的 R1 NOT RUN 清单",
                        "本代不落审计表（建表属 DDL，需授权）；已在交付报告中作为 NOT RUN 如实保留，不以 Mock 断言冒充真实链路",
                        "是（DDL 变更）"),
                new Defect("DEF-15", "P1", "CLOSED",
                        "R2 取证形制缺陷（自抓并已修）：SR2-B01 首两轮用 SpringApplicationBuilder.properties(...) 注入 "
                                + "app.access.enabled=false，该形制落进 defaultProperties，优先级低于打包内 application.yml，"
                                + "装配诊断实测 enabled(raw)=true 且闸件 bean（accessAssemblyGuard）确已在册——"
                                + "即「prod 档关闭鉴权」这一场景当时根本没被关掉，拒绝面无法取证；"
                                + "若只跑单元层（SR2-01 十三行真值表）与结构族（SD-02 行首注解判定），会误判 DEF-01 已被真实验证",
                        "logs/D80/R2-boot-1.log 与 logs/D80/R2-boot-3.log（两次 SR2-B01 失败原文）；"
                                + "logs/D80/R2-boot-probe.log（决定性诊断：activeProfiles=[prod]｜required-profiles=prod｜enabled(raw)=true｜"
                                + "guardBeans=[accessAssemblyGuard]）；"
                                + "AccessAssemblyR2BootTest#baseArgs 的形制注释；docs/evidence/D80/security/r2-boot-http-evidence.md"
                                + "（改用 --key=value 命令行形制后 SR2-B01 PASS，异常链含 R2-01）",
                        "修复＝取证注入改为命令行形制（优先级高于配置文件，且与真实部署 java -jar app.jar --app.access.enabled=false 同形制），"
                                + "并把属性优先级事实与实测值写进 baseArgs javadoc，防下代退回 properties(...)。"
                                + "本项还纠偏一处误诊：首轮曾怀疑闸件被 @ConditionalOnProperty 条件化，"
                                + "经源码与写入轨迹双向核查该注解从未落进本件（「摘除」编辑实为无操作），故只登记取证形制缺陷、不虚构代码缺陷。"
                                + "结论分层已固化：属性优先级与真实装配只能由真容器给出，单元与结构族均测不到",
                        "否（本轮已修，且有「失败日志→诊断→修复→通过日志」完整链）"));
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
                        "DEF-06", "DEF-07", "DEF-08", "DEF-09", "DEF-10",
                        "DEF-11", "DEF-12", "DEF-13", "DEF-14", "DEF-15"), ids,
                "在册缺陷编号必须连续且无跳号（新增/关闭须同步本清单），实=" + ids);
        // R2 现算：本轮要求关闭的 DEF-01..06 全部转 CLOSED，新增 4 项 R2 事实/阻塞项
        // ＋ 1 项 R2 自抓接线缺陷（DEF-15，已闭合）
        assertEquals(4, REGISTER.stream().filter(d -> "OPEN".equals(d.status())).count(),
                "未闭合缺陷枚数（口径：REGISTER 中 status=OPEN，即 DEF-11..14）");
        assertEquals(11, REGISTER.stream().filter(d -> "CLOSED".equals(d.status())).count(),
                "已闭合缺陷枚数（口径：REGISTER 中 status=CLOSED）");
        for (String mustClose : List.of("DEF-01", "DEF-02", "DEF-03", "DEF-04", "DEF-05", "DEF-06")) {
            Defect d = REGISTER.stream().filter(x -> x.id().equals(mustClose)).findFirst().orElseThrow();
            assertEquals("CLOSED", d.status(),
                    "用户验收要求 DEF-01..06 必须落实，未闭合不得写 CLOSED：" + mustClose);
        }
        // 反向防「靠改状态掩盖缺陷」：CLOSED 项的 action 必须引用至少一处本轮在册证据锚点
        List<String> hollow = new ArrayList<>();
        for (Defect d : REGISTER) {
            if ("CLOSED".equals(d.status())
                    && d.action().length() < 40
                    && !d.action().contains("本轮")) {
                hollow.add(d.id());
            }
        }
        assertEquals(List.of(), hollow, "CLOSED 项必须留下可核查的处置说明，不得只翻状态，空心得=" + hollow);
    }

    // ------------------------------------------------------------------
    // SD-02 DEF-01 事实锁定
    // ------------------------------------------------------------------

    @Test
    @Order(2)
    @DisplayName("SD-02 DEF-01 闭合锁：默认启用三证＋强制档在册＋不得用 matchIfMissing 绕闸")
    void defaultOnIsTripleChecked() {
        String yml = ToolSurfaceFixture.readSource("src/main/resources/application.yml");
        // 证据 1：配置层默认值已翻成启用（DEF-01 的闭合面）
        assertTrue(yml.contains("APP_ACCESS_ENABLED:true"),
                "主配置必须以 true 为 app.access.enabled 的兜底值（默认启用），实未命中");
        // 证据 2：强制启用档在册，生产档不可静默关闭
        assertTrue(yml.contains("required-profiles: prod"),
                "required-profiles 必须显式为 prod（生产必须启用）");
        assertTrue(yml.contains("APP_ACCESS_ENFORCE_ADMIN:false"),
                "enforce-admin 仍默认关闭（在册唯一消费者是 SyncAdminBoundaryConfiguration；本轮不扩大管理员面）");
        // 证据 3：装配条件本身不变，翻转只发生在配置层——保留「键缺失＝不装配」的容器语义
        assertFalse(SecurityScan.sourceOf("AccessConfiguration").contains("matchIfMissing"),
                "装配条件出现 matchIfMissing 即绕过配置层与启动闸，属契约变更须先授权");
        assertFalse(new com.zl.d80.access.AccessProperties().isEnabled(),
                "字段兜底必须仍为 false（与条件注解同语义）；开启态由配置层提供，两态分叉已在 javadoc 说明");
        // 证据 4：不受开关条件化的启动闸必须存在（否则「关闭」= 无监管）
        String asm = SecurityScan.sourceOf("AccessAssemblyGuard");
        // 启动闸不得被该开关条件化（按行判定：类 javadoc 必须解释条件装配形制，裸 contains 会误命中）
        assertFalse(annotatedAtLineStart(SecurityScan.sourceOf("AccessAssemblyGuard"), "@ConditionalOnProperty"),
                "启动闸不得被 app.access.enabled 条件化——关闭态更需要闸在场");
        for (String token : List.of("R2-01", "R2-02", "R2-03", "R2-04")) {
            assertTrue(asm.contains(token), "启动闸缺失判定编号：" + token);
        }
    }

    // ------------------------------------------------------------------
    // SD-03 DEF-02 事实锁定
    // ------------------------------------------------------------------

    @Test
    @Order(3)
    @DisplayName("SD-03 DEF-02 闭合锁：会话双表与领域模型带租户/部门轴，迁移件不得含破坏性动作")
    void sessionTenantAxisIsInPlace() {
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
        assertTrue(fields.contains("tenantId"), "DEF-02 闭合面：会话模型必须带租户轴，实=" + fields);
        assertTrue(fields.contains("deptId"), "DEF-02 闭合面：会话模型必须带部门轴，实=" + fields);
        assertTrue(fields.contains("ownerId"), "owner 轴必须保留（租户是叠加维度，不是替代）");

        String schema = ToolSurfaceFixture.readSource("src/main/resources/db/schema-chat-history.sql");
        assertTrue(countOf(schema, "tenant_id") >= 2,
                "chat_session 与 chat_message 两张表都必须落租户列，实测命中=" + countOf(schema, "tenant_id"));
        assertTrue(countOf(schema, "dept_id") >= 2,
                "部门列同步落表（与租户同址判定，免 JOIN）");

        // 迁移件：必须幂等、可回滚、且不含破坏性动作（用户硬约束：不可逆风险须暂停）
        String ddl = ToolSurfaceFixture.readSource("src/main/resources/db/migration/D76-R2-01-chat-session-tenant.sql");
        String backfill = ToolSurfaceFixture.readSource("src/main/resources/db/migration/D76-R2-02-chat-session-backfill.sql");
        String rollback = ToolSurfaceFixture.readSource("src/main/resources/db/migration/D76-R2-01-rollback.sql");
        for (String script : List.of(ddl, backfill, rollback)) {
            String lower = script.toLowerCase();
            assertFalse(lower.contains("drop table"), "迁移件禁止 DROP TABLE（不可逆）");
            assertFalse(lower.contains("truncate"), "迁移件禁止 TRUNCATE（不可逆）");
        }
        assertFalse(ddl.toLowerCase().contains("delete from"), "加列件不得含 DELETE");
        assertTrue(ddl.toLowerCase().contains("information_schema"),
                "加列件必须按 information_schema 探测，保证可重复执行（幂等）");
        assertTrue(backfill.contains("two_auth_principal"),
                "回填必须承认可信凭据表的唯一映射作为证据来源之一");
        assertTrue(backfill.contains("chat_session_tenant_backfill_map"),
                "人工归属决策必须经登记表进入，留下可审计证据链");
        // 关键反向锁：回填的租户值只能来自映射表的列，不得出现任何字面量租户
        //（否则就是「按 owner 名猜归属」，DEF-02 明令禁止；匿名池 ut-default/dev-user 亦不得被赋租户）
        Matcher literal = Pattern
                .compile("(?i)tenant_id\\s*=\\s*'").matcher(backfill);
        assertFalse(literal.find(),
                "回填件出现 tenant_id = '<字面量>' 即按名猜归属，必须来自凭据表或登记表列");
        assertTrue(backfill.contains("ANONYMOUS_POOL"),
                "匿名共享池必须被显式分类为「默认不回填」，而不是静默漏掉");
        assertFalse(backfill.toLowerCase().contains("delete from chat_session"),
                "回填件不得删除历史行——未归属行只能拒读，删数据必须另行授权");
        assertFalse(fields.contains("deviceScopes"),
                "本代不给会话加设备轴（设备域在工具/文档面），避免超出 DEF-02 所需");
        String authSchema = ToolSurfaceFixture.readSource("src/main/resources/db/schema-two-auth-principal.sql");
        assertTrue(authSchema.toLowerCase().contains("tenant_id"),
                "对照面：凭据表带租户列，证明租户轴是系统既有概念，R2 只是补齐会话面");
    }

    // ------------------------------------------------------------------
    // SD-04 DEF-03/DEF-04 事实锁定
    // ------------------------------------------------------------------

    @Test
    @Order(4)
    @DisplayName("SD-04 DEF-03/04 闭合锁：开发身份开关独立且默认封死，会话主链检索段已接权限")
    void devUserGateAndCorpusPermissionAreLocked() {
        // ---- DEF-03：后门从「无条件生效」改为「独立开关＋默认关闭＋无身份即拒」 ----
        String props = SecurityScan.sourceOf("HistoryProperties");
        assertTrue(props.contains("X-Dev-User"), "开发身份头名必须显式在册，不得散落到调用点");
        assertTrue(props.contains("devUserEnabled = false"),
                "DEF-03 的独立开关默认必须关闭（且不复用 app.access.enabled，两维独立）");
        assertFalse(props.contains("defaultOwner"),
                "匿名 owner 字段必须已移除——无身份即归属该 owner 本身就是越权面");
        String service = SecurityScan.sourceOf("ChatHistoryService");
        assertFalse(service.contains("getDefaultOwner()"), "会话面不得再消费匿名 owner");
        assertTrue(service.contains("isDevUserEnabled()"), "会话面必须经独立开关判定身份来源");
        assertTrue(service.contains("AUTH_REQUIRED"),
                "无可信身份的拒绝必须走稳定码通道（与身份闸口径一致）");
        assertTrue(service.contains("SessionActor"), "可信身份必须整条携带租户/部门（不接受裸 owner）");
        String yml = ToolSurfaceFixture.readSource("src/main/resources/application.yml");
        assertTrue(yml.contains("dev-user-enabled: false"), "主配置必须显式给出关闭态");
        boolean ownerKeyActive = false;
        for (String line : yml.split("\n")) {
            if (line.trim().startsWith("default-owner:")) {
                ownerKeyActive = true;
            }
        }
        assertFalse(ownerKeyActive, "配置面不得残留生效的匿名 owner 键（注释提及历史键名允许）");

        // ---- DEF-04：会话主链检索段必须消费服务端 PermissionScope ----
        String orchestrator = SecurityScan.sourceOf("KnowledgeChatOrchestrator");
        assertTrue(orchestrator.contains("AuthContextHolder"),
                "会话编排件必须从服务端上下文取身份，禁止接受请求参数里的 userId/tenantId");
        assertTrue(orchestrator.contains("AccessPolicyService") && orchestrator.contains("canReadDocument"),
                "会话主链必须复用既有策略件（其内部即 PermissionScope/allows 代数），不得自写租户字符串比较");
        assertFalse(orchestrator.contains("getTenantId().equals("),
                "禁止在编排件里手写归属比较（会绕开部门/设备轴，形成第二套判定）");
        assertTrue(orchestrator.contains("search(invocation.userMessage(), scope.predicate())"),
                "会话主链必须调用带谓词的重载（单参版＝未授权内容可进上下文）");
        assertTrue(orchestrator.contains("KnowledgeDocumentAttributionReader"),
                "文档归属判定必须复用工具轨同一实现，不得另造第二套归因规则");
        assertTrue(orchestrator.contains("dropped"),
                "被剔除的语料数必须入会话观测面（否则越权被拒这件事不可审计）");
        String retrieval = SecurityScan.sourceOf("KnowledgeRetrievalService");
        assertTrue(retrieval.contains("Predicate"),
                "内存语料轨必须支持谓词下推，且判定发生在评分/排序/截断之前");
        assertFalse(retrieval.contains("PermissionScope") || retrieval.contains("AuthContextHolder"),
                "权限判定不得下沉进语料组件（分层口径：编排件判定、语料件执行）——"
                        + "若某天要合并，必须先改本判据并说明理由");
        String similarity = SecurityScan.sourceOf("SimilarityRetrievalService");
        assertTrue(similarity.contains("AUTH_CONTEXT_MISSING"),
                "另一轨（相似度检索）的自拒口径必须保持在位，两轨现在同向 fail-closed");
    }

    // ------------------------------------------------------------------
    // SD-05 DEF-10 整改防回潮
    // ------------------------------------------------------------------

    @Test
    @Order(5)
    @DisplayName("SD-05 DEF-10/06 反向防回潮：四写端点仍 ADMIN，四读端点已补身份闸且无伪造行级判据")
    void promptWriteGateIsInPlace() {
        for (String key : List.of("POST /api/v1/ai/prompts",
                "PUT /api/v1/ai/prompts/{templateId}",
                "PATCH /api/v1/ai/prompts/{templateId}/status",
                "DELETE /api/v1/ai/prompts/{templateId}")) {
            Endpoint e = find(key);
            assertTrue(e.tokens().contains(GuardToken.ADMIN),
                    "写端点必须 ADMIN（整改回潮即红），实=" + e.tokens() + " via=" + e.viaHelper() + " @ " + key);
        }
        // DEF-06 闭合形态：读面从「零判据」改为「身份闸」，但不得伪造行级判据（表无租户列）
        for (String key : List.of("GET /api/v1/ai/prompts", "GET /api/v1/ai/roles",
                "GET /api/v1/ai/prompts/{templateId}",
                "GET /api/v1/ai/prompts/{templateId}/versions")) {
            Endpoint e = find(key);
            assertTrue(e.tokens().contains(GuardToken.REQ),
                    "读面必须已补身份闸（禁止匿名枚举配置），实=" + e.tokens() + " @ " + key);
            assertFalse(e.tokens().contains(GuardToken.SCOPE),
                    "prompt_template 无租户列，不得用无依据的行级谓词伪装隔离，实=" + e.tokens());
        }
        String src = SecurityScan.sourceOf("PromptTemplateController");
        assertTrue(src.contains("ObjectProvider<AccessGuard>"),
                "必须沿用 ObjectProvider 形制（硬依赖会让关闭态装配失败，破零差异）");
        assertTrue(src.contains("getIfAvailable()"),
                "必须显式处理 bean 缺席（关闭态零行为的实现证据）");
        assertFalse(src.contains("当前模块没有登录/权限体系"),
                "旧的自认无鉴权 javadoc 必须已改写（承诺与实现不得再分叉）");
        // DEF-06 资源属性必须显式定性在册
        assertTrue(src.contains("GLOBAL_CONFIG"), "提示词读面必须定性为 GLOBAL_CONFIG");
        assertTrue(src.contains("防漂移"),
                "必须写下「出现租户列 ⇒ 读面必须升级为行级判据」的双向锁定，防未来静默漂移");
        // 防漂移：schema 侧若真加了租户列，本臂必须与控制器面同时改
        String promptSchema = ToolSurfaceFixture.readSource("src/main/resources/db/schema-prompt-template.sql");
        boolean schemaHasTenant = promptSchema.toLowerCase().contains("tenant_id");
        assertEquals(schemaHasTenant, src.contains("canReadDocument") || src.contains("PermissionScope"),
                "结构性对账：schema 带租户列 ⇔ 读面必须有行级判据（当前两侧都应为否），实 schema="
                        + schemaHasTenant);
    }

    // ------------------------------------------------------------------
    // SD-07 DEF-05 入口加闸＋DEF-06 其余资源属性
    // ------------------------------------------------------------------

    @Test
    @Order(7)
    @DisplayName("SD-07 DEF-05/06 闭合锁：三枚检索入口显式 require() 且下游判据保留，工具/运维面已定性")
    void entryGatesAndResourceAttributesAreLocked() {
        for (String key : List.of("POST /api/v1/rag/answer",
                "POST /api/v1/hybrid/rag/answer",
                "POST /api/v1/two/knowledge/retrieval/search")) {
            Endpoint e = find(key);
            assertTrue(e.guardedInController(),
                    "DEF-05：检索/答案入口必须在控制器面即拒（不再依赖下游两跳自拒），实=" + e.tokens());
            assertTrue(e.tokens().contains(GuardToken.REQ), "入口判据必须是身份闸 REQ，实=" + e.tokens());
        }
        // 下游服务判据不得因入口加闸而被摘除（纵深防御，用户明令「保留下游服务授权检查」）。
        // 承载件按 R2 实测链路锁定：rag/two 复用 SimilarityRetrievalService 的向量谓词下推，
        // hybrid 经 HybridSearchService 取 PermissionScope。
        assertTrue(SecurityScan.sourceOf("SimilarityRetrievalService").contains("vectorFilterOp"),
                "RAG／两空间轨的向量权限谓词必须仍在位（入口加闸是叠加，不是替代）");
        assertTrue(SecurityScan.sourceOf("HybridSearchService").contains("scopeFor"),
                "混合轨的权限范围计算必须仍在位");
        assertTrue(SecurityScan.sourceOf("TwoSpaceComponents").contains("SimilarityRetrievalService"),
                "两空间检索必须仍经带权限谓词的相似度检索件（该轨无自有过滤实现）");
        assertTrue(SecurityScan.sourceOf("RagController").contains("getIfAvailable")
                        && SecurityScan.sourceOf("HybridRagController").contains("getIfAvailable")
                        && SecurityScan.sourceOf("TwoKnowledgeRetrievalController").contains("getIfAvailable"),
                "三枚入口必须沿用 ObjectProvider＋缺席即拒的可信形制，不得硬依赖 AccessGuard bean");

        String tools = SecurityScan.sourceOf("ToolCatalogController");
        assertTrue(tools.contains("GLOBAL_CAPABILITY"), "工具目录必须定性 GLOBAL_CAPABILITY");
        assertTrue(tools.contains("app.tool.enabled"),
                "必须留下「目录受开关注释约束、无身份即禁枚举」的在册说明");
        Endpoint catalog = find("GET /api/v1/tools/catalog");
        assertTrue(catalog.tokens().contains(GuardToken.REQ), "工具目录读面必须已补身份闸");
        assertTrue(find("GET /api/v1/tools/{name}/schema").tokens().contains(GuardToken.REQ),
                "工具 schema 读面必须已补身份闸");

        String embedding = SecurityScan.sourceOf("EmbeddingController");
        assertTrue(embedding.contains("GLOBAL_OPS_METADATA"), "模型元信息必须定性 GLOBAL_OPS_METADATA");
        assertTrue(find("GET /api/v1/embeddings/model").tokens().contains(GuardToken.REQ),
                "DEF-06：运维元信息不再匿名可读（口径版本可被外部枚举即情报面）");
        assertTrue(embedding.contains("OUT_OF_SCOPE") || embedding.contains("不属租户私有资产"),
                "「非租户私有资产」的原结论必须保留在册（结论不变，仅取消匿名可读）");
    }

    /** 判定注解是否被施加（行首），避免 javadoc 提及造成误命中。 */
    private static boolean annotatedAtLineStart(String source, String annotation) {
        for (String line : source.split("\n")) {
            if (line.trim().startsWith(annotation)) {
                return true;
            }
        }
        return false;
    }

    private static int countOf(String haystack, String needle) {
        int n = 0;
        int from = 0;
        while (true) {
            int at = haystack.indexOf(needle, from);
            if (at < 0) {
                return n;
            }
            n++;
            from = at + needle.length();
        }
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
                ToolSurfaceFixture.readSource("src/test/java/com/zl/d80/architecture/LayerModel.java"));
        assertTrue(lookahead.find(), "DEF-08 的证据锚点（跨代串负向前瞻）必须能在守卫件中找到");
        assertEquals("80", lookahead.group(1), // D80-R1：随 LayerModel 负向前瞻换代同步（D79-R2 同款教训钉）
                "负向前瞻必须排除本代编号；排除上一代会让 AB-05 把本代包名全判为跨代串");
        assertFalse(layer.endsWith("78"), "包根必须已是本代而非上一代，实=" + layer);

        Path manifest = LayerModel.moduleRoot()
                .resolve("../../docs/evidence/D80/freeze/freeze-manifest.json").normalize();
        assertTrue(Files.exists(manifest),
                "DEF-09 闭合形态：冻结清单件必须在位（V5-G1/G2 的前置证据）");
        String manifestText = Files.readString(manifest);
        assertTrue(manifestText.contains("com.zl.d80.mcp"), "清单包名必须为本代，实片段="
                + manifestText.substring(0, Math.min(80, manifestText.length())));

        Path target = SecurityScan.evidenceDir().resolve("defect-register.md");
        SecurityScan.writeAndReadBack(target, renderRegister());
        assertTrue(Files.exists(target), "缺陷清单证据件必须落盘：" + target);
    }

    private String renderRegister() {
        StringBuilder sb = new StringBuilder();
        sb.append("# D80 缺陷清单（认证、授权与数据隔离）\n\n");
        sb.append("- 批次：").append(SecurityScan.batchId()).append("\n");
        sb.append("- 生成件：`SecurityDefectRegisterTest#SD-06`（每条状态由同进程臂现算判定）\n");
        sb.append("- 统计口径：登记 ").append(REGISTER.size()).append(" 条 = OPEN ")
                .append(REGISTER.stream().filter(d -> "OPEN".equals(d.status())).count())
                .append(" ＋ CLOSED ")
                .append(REGISTER.stream().filter(d -> "CLOSED".equals(d.status())).count()).append(" 条\n");
        sb.append("- 判定来源：AM 族（矩阵与代数）、SR 族（拒绝面与卫生）、SD 族（本件）；"
                .concat("所有数字为当前源码/配置/DDL 现扫，未引用任何他代计数\n"));
        sb.append("- 处置原则：R1 口径为「需 DDL／默认值翻转／契约收紧一律登记不擅改」；"
                + "R2 起该口径按用户本轮授权收窄——仅 DEF-01（默认值翻转）与 DEF-02（可空叠加列 DDL）"
                + "两项已获明确授权并落地，其余仍需授权的一律保留 OPEN，不得借整改之名扩大授权面\n\n");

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

        // R2 修正：闭合段与裁决段一律由 REGISTER 现算渲染。
        // R1 版此处是硬编码表格，曾出现「声明 CLOSED 10 条、表里只渲染 4 条」，
        // 且裁决段停留在整改前旧口径（仍推荐「保持 false」），与已落地事实矛盾。
        sb.append("\n## 二、已闭合（CLOSED，由 REGISTER 现算渲染）\n\n");
        sb.append("| 编号 | 级别 | 缺陷事实与整改 | 处置说明 | 防回潮证据锚点 |\n");
        sb.append("| --- | --- | --- | --- | --- |\n");
        for (Defect d : REGISTER) {
            if (!"CLOSED".equals(d.status())) {
                continue;
            }
            sb.append("| ").append(d.id()).append(" | ").append(d.severity())
                    .append(" | ").append(d.fact())
                    .append(" | ").append(d.action())
                    .append(" | `").append(d.evidence()).append("` |\n");
        }

        sb.append("\n## 三、R2 之后仍开放的用户裁决项\n\n");
        sb.append("| 项 | 关联缺陷 | 已采推荐（用户默许推荐案） | 备选 | 影响 |\n");
        sb.append("| --- | --- | --- | --- | --- |\n");
        sb.append("| 历史 2604 行未归属会话如何处置 | DEF-11 | 保持 fail-closed（NULL＝拒读），"
                + "需找回的会话由人工逐条写入 chat_session_tenant_backfill_map 后再回填 | "
                + "授权一次性清理匿名池（ut-default／dev-user） | 不裁决则历史会话在任何租户视图中持续不可见 |\n");
        sb.append("| 是否给 prompt_template 加租户列 | DEF-12 | 本轮不加：先裁决「模板是否允许租户私有化」；"
                + "已落双向防漂移锁 | 加列并迁移 26 行 | 不加则任一持身份主体可读全部模板正文（正文进系统提示词） |\n");
        sb.append("| 是否建 d80_admin_audit 拒绝审计表 | DEF-14 | 下代建表；本轮如实保留 NOT RUN，"
                + "不以 Mock 断言冒充持久化审计 | 以应用日志替代 | 不建表则越权／拒绝事件无法事后对账 |\n");
        sb.append("| 生产发布参数如何固定 | DEF-01／DEF-13 | 双证部署：SPRING_PROFILES_ACTIVE=prod ＋ "
                + "APP_ACCESS_ENABLED=true；required-profiles 刻意不挂环境变量占位符，防一个变量解除强制面 | "
                + "依赖默认值不设 profile | 显式把 enabled 置 false 会被启动闸拒启动，这是设计而非故障 |\n");
        sb.append("| 本机／CI 联调如何取身份 | DEF-13 | 用 R2-03 模板登记 d80-r2-* 合成凭据，"
                + "验收后按前缀 DELETE（SR2-B03 即此形制，实测归零） | 常驻开发凭据（不推荐） | "
                + "无凭据则开启态全部 /api/v1/** 为 AUTH_REQUIRED，属预期行为 |\n");

        sb.append("\n## 四、路由轨身份语义（本轮判定为「不改判据」）\n\n");
        sb.append("`RoutePrincipal.of(null, writeAdmitted)` 在身份缺席时仍保留写许可，看似缺陷，实测三重依据成立：\n");
        sb.append("1. 类 javadoc 明文：`writeAdmitted` 取自 `ToolCatalog#isWriteAdmitted`，**不是自研判据**；\n");
        sb.append("2. 在册测试锁定现状语义（路由入口身份与未授权族用例），改判据即破契约；\n");
        sb.append("3. `RouteGate` 另有 `requiresIdentity()` 与 ROLE 闸（等价 `requireAdmin()`）构成纵深。\n");
        sb.append("故本轮登记为**疑问项**（见 proj_docs 裁决清单），并以测试验证「无身份写轨确实被拒」，不制造假门禁。\n");
        // 完整性自检（R2 新增）：在册每条缺陷都必须在渲染件里出现，OPEN/CLOSED 行数必须与声明一致。
        // 加这条的直接原因是 R1 版闭合段为硬编码，声明 14 条实渲 10 条，属文档口径漂移。
        String rendered = sb.toString();
        for (Defect d : REGISTER) {
            if (!rendered.contains("| " + d.id() + " |")) {
                throw new AssertionError("缺陷 " + d.id() + " 已在 REGISTER 但未渲染进清单＝两口径分叉");
            }
        }
        long renderedOpen = REGISTER.stream()
                .filter(d -> "OPEN".equals(d.status()) && rendered.contains("| " + d.id() + " |"))
                .count();
        long renderedClosed = REGISTER.stream()
                .filter(d -> "CLOSED".equals(d.status()) && rendered.contains("| " + d.id() + " |"))
                .count();
        if (renderedOpen != REGISTER.stream().filter(d -> "OPEN".equals(d.status())).count()
                || renderedClosed != REGISTER.stream().filter(d -> "CLOSED".equals(d.status())).count()) {
            throw new AssertionError("渲染行数与状态计数不一致：open=" + renderedOpen
                    + " closed=" + renderedClosed);
        }
        if (rendered.contains("保持 false，另立开关")) {
            throw new AssertionError("清单残留整改前旧口径（曾推荐默认保持 false）＝未随代更新");
        }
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
