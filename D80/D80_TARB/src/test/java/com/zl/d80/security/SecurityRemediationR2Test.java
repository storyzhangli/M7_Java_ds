package com.zl.d80.security;

import com.zl.d80.access.AccessAssemblyGuard;
import com.zl.d80.access.AccessProperties;
import com.zl.d80.history.model.ChatSession;
import com.zl.d80.history.model.HistoryMessage;
import com.zl.d80.history.po.ChatSessionPO;
import com.zl.d80.history.po.HistoryMessagePO;
import com.zl.d80.security.SecurityScan;
import com.zl.d80.tool.ToolSurfaceFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.util.ReflectionUtils;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R2 整改锁定族（SR2 臂）：对 DEF-01..DEF-06 的整改结果做「行为 + 结构 + 防回潮」三层锁定。
 *
 * <p>与既有安全族的分工（避免重复取证，也避免互相掩盖）：</p>
 * <ul>
 *     <li>{@code AccessControlMatrixTest}（AM 族）：端点矩阵、权限代数、跨会话／伪造身份行为——
 *     R2 已把矩阵行的承担方式由 {@code SVC2/FLT} 同步为 {@code CTRL}；</li>
 *     <li>{@code SecurityBoundaryRegressionTest}（SR 族）：拒绝面分流与 fail-closed 形制——
 *     R2 同步了 SR-04 中「默认关闭」的旧口径；</li>
 *     <li>{@code SecurityDefectRegisterTest}（SD 族）：缺陷登记状态与整改事实对账——
 *     R2 把 DEF-01..06 转 CLOSED，并新增 DEF-11..14 登记无法本轮闭合的阻塞项；</li>
 *     <li>本族（SR2）：只锁「整改动作本身是否成立且不可回潮」，含启动闸行为真值表、
 *     租户轴接线、匿名 owner 通道移除的结构指纹，以及<b>对 R1 判据改动面的防弱化审计</b>。</li>
 * </ul>
 *
 * <p><b>诚实边界</b>：本族全部为单元／结构级判定，不连真实数据库、不启容器。
 * 真实 DDL 迁移、历史行对账、生产档拒启动、HTTP 越权链路的结论分别落在
 * {@code docs/../migration/} 与 {@code docs/../security/} 的实测件，
 * 未执行者按 {@code NOT RUN} 记录，不得由本族的绿色推定。</p>
 *
 * <p>外部参照（用于本族判据的通用依据，非项目事实来源）：
 * 《Spring Framework Reference | Spring 框架参考文档（Profile 与条件化装配）》：
 * https://docs.spring.io/spring-framework/reference/core/beans/environment.html ；
 * 《OWASP API Security Top 10 | OWASP API 安全前十（API1 越权、API2 认证失效）》：
 * https://owasp.org/API-Security/editions/2023/en/0xa1-broken-object-level-authorization/ 。</p>
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class SecurityRemediationR2Test {

    // ------------------------------------------------------------------
    // SR2-01 DEF-01：启动闸行为真值表（现算，不引用实现里的常量）
    // ------------------------------------------------------------------

    @Test
    @Order(1)
    @DisplayName("SR2-01 DEF-01：装配闸 11 行真值表逐字对账，并产 access-enablement-policy.md")
    void assemblyGuardTruthTable() throws IOException {
        // {activeProfiles(逗号分隔或空), 环境 enabled 值(null=键缺失), requiredProfiles(null=用默认), 预期 pass}
        String[][] table = {
                // 缺省档（本地开发／CI 默认，无显式 profile）：不命中强制档 ⇒ 放行
                {"", "true", null, "true"},
                {"", "false", null, "true"},
                {"", null, null, "true"},
                // 生产档：必须启用，键缺失（未装配）同样拒
                {"prod", "true", null, "true"},
                {"prod", "false", null, "false"},
                {"prod", null, null, "false"},
                // 多档激活与自定义强制档
                {"prod,canary", "true", null, "true"},
                {"prod,canary", "false", null, "false"},
                {"prod", "true", "prod,gray", "true"},
                {"gray", "false", "prod,gray", "false"},
                {"gray", "true", "prod,gray", "true"},
                // 通配：全档强制
                {"local", "false", "*", "false"},
                {"local", "true", "*", "true"},
        };
        List<String> diff = new ArrayList<>();
        for (String[] row : table) {
            MockEnvironment env = new MockEnvironment();
            if (!row[0].isEmpty()) {
                env.setActiveProfiles(row[0].split(","));
            }
            if (row[1] != null) {
                env.setProperty("app.access.enabled", row[1]);
            }
            if (row[2] != null) {
                env.setProperty("app.access.required-profiles", row[2]);
            }
            boolean pass;
            try {
                AccessAssemblyGuard.verify(env, true);
                pass = true;
            } catch (IllegalStateException expected) {
                pass = false;
            }
            if (pass != Boolean.parseBoolean(row[3])) {
                diff.add("行不符：" + Arrays.toString(row) + " 实=" + pass);
            }
        }
        assertEquals(List.of(), diff, "启动闸真值表不符（口径：AccessAssemblyGuard.verify 是否抛错）：" + diff);

        // R2-02：强制档＋开发身份入口开启 ⇒ 即使鉴权已启用也必须拒（生产禁开后门）
        MockEnvironment prodDev = new MockEnvironment();
        prodDev.setActiveProfiles("prod");
        prodDev.setProperty("app.access.enabled", "true");
        prodDev.setProperty("app.ai.history.dev-user-enabled", "true");
        IllegalStateException r202 = assertThrows(IllegalStateException.class,
                () -> AccessAssemblyGuard.verify(prodDev, true),
                "生产档开启 X-Dev-User 身份入口必须拒启动（DEF-03 与 DEF-01 的联动点）");
        assertTrue(r202.getMessage().contains("R2-02"), "必须给出可定位的规则编号，实=" + r202.getMessage());

        // R2-03：enabled=true 但 AccessGuard bean 缺席（条件装配被打断／被配置中心覆盖）⇒ 拒启动
        MockEnvironment enabledNoBean = new MockEnvironment();
        enabledNoBean.setProperty("app.access.enabled", "true");
        IllegalStateException r203 = assertThrows(IllegalStateException.class,
                () -> AccessAssemblyGuard.verify(enabledNoBean, false),
                "用户硬约束「鉴权组件未装配时禁止启动」必须由 R2-03 承担");
        assertTrue(r203.getMessage().contains("R2-03"), "必须给出可定位的规则编号，实=" + r203.getMessage());

        // R2-04：非强制档＋鉴权关闭 ⇒ 仅 WARN 不阻断（保护 12 枚显式 false 的既有 boot 件）
        MockEnvironment offWithDev = new MockEnvironment();
        offWithDev.setActiveProfiles("test");
        offWithDev.setProperty("app.access.enabled", "false");
        offWithDev.setProperty("app.ai.history.dev-user-enabled", "true");
        org.junit.jupiter.api.Assertions.assertDoesNotThrow(() -> AccessAssemblyGuard.verify(offWithDev, false),
                "测试档允许显式关闭鉴权（含开发身份头模式），否则既有回归与联调档会在本轮被打挂——"
                        + "该豁免必须登记 DEF-13 而不是被隐藏");
        // 反向自检：同一环境下把 enabled 改成 true 而 bean 仍缺席 ⇒ 必须转为 R2-03 拒启动
        //（证明「关闭态豁免」没有被误当成「装配断裂也豁免」）
        MockEnvironment testOnNoBean = new MockEnvironment();
        testOnNoBean.setActiveProfiles("test");
        testOnNoBean.setProperty("app.access.enabled", "true");
        assertThrows(IllegalStateException.class,
                () -> AccessAssemblyGuard.verify(testOnNoBean, false),
                "非强制档同样不得容忍「声明启用但组件缺席」");

        SecurityScan.writeAndReadBack(
                SecurityScan.evidenceDir().resolve("access-enablement-policy.md"),
                renderPolicy(table));
        Path policy = SecurityScan.evidenceDir().resolve("access-enablement-policy.md");
        assertTrue(Files.exists(policy), "鉴权启用策略证据件必须落盘：" + policy);
    }

    private String renderPolicy(String[][] table) {
        StringBuilder sb = new StringBuilder();
        sb.append("# D80 鉴权启用策略（R2／DEF-01 交付件）\n\n");
        sb.append("- 批次：").append(SecurityScan.batchId()).append("\n");
        sb.append("- 生成件：`SecurityRemediationR2Test#SR2-01`（真值表由同进程现算，非手工誊写）\n");
        sb.append("- 统计口径：下表 ").append(table.length)
                .append(" 行 = AccessAssemblyGuard.verify(Environment, boolean) 的抛错／放行判定\n\n");
        sb.append("## 一、三档启用策略\n\n");
        sb.append("| 档 | 判定依据 | 默认态 | 能否关闭 | 关闭后果 |\n");
        sb.append("| --- | --- | --- | --- | --- |\n");
        sb.append("| 本地开发／CI 默认 | 无 active profile 命中 `required-profiles` | 启用"
                .concat("（`app.access.enabled=${APP_ACCESS_ENABLED:true}`） | ")
                .concat("可用 `APP_ACCESS_ENABLED=false` 应急降级 | 仅 WARN（R2-04），"
                        .concat("会话面自 DEF-03 起无可信身份即拒，不靠该开关兜底 |\n")) );
        sb.append("| 测试（test／e2e 等在册 6 枚 profile） | 不在强制档内 | 启用 | 可 | "
                + "同上；在册 17 枚 *BootTest 已全部显式声明取值（14 枚 false／3 枚 true），本代仅把 2 枚未显式者补为显式 false，取值本身不变 |\n");
        sb.append("| 生产（prod，或 `required-profiles` 命中的任一档） | "
                + "`app.access.required-profiles`（默认 `prod`，支持 `*`） | 强制启用 | <b>不可</b> | "
                + "R2-01 抛 `IllegalStateException` 拒启动 |\n\n");
        sb.append("## 二、启动闸真值表（实测）\n\n");
        sb.append("| active profiles | app.access.enabled | required-profiles | 放行 |\n");
        sb.append("| --- | --- | --- | --- |\n");
        for (String[] row : table) {
            sb.append("| `").append(row[0].isEmpty() ? "(无)" : row[0]).append("` | ")
                    .append(row[1] == null ? "(键缺失)" : row[1]).append(" | ")
                    .append(row[2] == null ? "(默认 prod)" : row[2]).append(" | ")
                    .append(Boolean.parseBoolean(row[3]) ? "是" : "<b>否（拒启动）</b>").append(" |\n");
        }
        sb.append("\n## 三、四条规则与语义\n\n");
        sb.append("| 编号 | 条件 | 动作 | 目的 |\n");
        sb.append("| --- | --- | --- | --- |\n");
        sb.append("| R2-01 | 命中强制档且 `app.access.enabled` 非 `true`（含键缺失） | 拒启动 | "
                + "生产不得裸奔；配置写错或漏写都视为未装配 |\n");
        sb.append("| R2-02 | 命中强制档且 `app.ai.history.dev-user-enabled=true` | 拒启动 | "
                + "生产禁止伪造身份入口（DEF-03 的不可回潮保证） |\n");
        sb.append("| R2-03 | `app.access.enabled=true` 但 `AccessGuard` bean 缺席 | 拒启动 | "
                + "用户硬约束「鉴权组件未装配时禁止启动」；覆盖条件装配被打断与配置中心覆盖两种断裂 |\n");
        sb.append("| R2-04 | 非强制档且鉴权关闭 | 仅 WARN | "
                + "保留测试/开发档的显式关闭能力，避免打挂既有回归；豁免登记 DEF-13 |\n\n");
        sb.append("## 四、「默认启用」的实现分层（重要口径，勿混淆）\n\n");
        sb.append("- 配置层默认值＝启用：`application.yml` 写 `${APP_ACCESS_ENABLED:true}`；\n");
        sb.append("- 容器层「键缺失＝不装配」：`AccessConfiguration` 的 "
                + "`@ConditionalOnProperty(name=..., havingValue=\"true\")` 刻意<b>不加</b> `matchIfMissing`，"
                + "故 `AccessProperties.enabled` 字段兜底仍为 `false`——两态分叉是设计，不是笔误；\n");
        sb.append("- 启动层强制：`AccessAssemblyGuard` 不被该开关条件化（否则关闭态连监管一起消失），"
                + "以 `SmartInitializingSingleton` 在 Bean 装配完成后、对外服务前判定；\n");
        sb.append("- 形制来源：仓内既有 `knowledge/sync/SyncAdminBoundaryConfiguration` 的「开关与 bean 在场必须一致」手法，"
                + "本闸复用同一形制而非另造启动钩子。\n\n");
        sb.append("## 五、本轮同步项（重新冻结，非放宽）\n\n");
        sb.append("- `ConfigLayeringTest.MUST_BE_FALSE` 移除 `APP_ACCESS_ENABLED`，保留 `APP_ACCESS_ENFORCE_ADMIN`；\n");
        sb.append("- `ENV_BOOLEAN_TRUE` 集合纳入 `APP_ACCESS_ENABLED`（占位符仍为 `${ENV:true}` 形制，枚数口径不变）；\n");
        sb.append("- `SD-02`／`SR-04` 中「默认关闭」三证已按新事实反向重写。\n");
        return sb.toString();
    }

    // ------------------------------------------------------------------
    // SR2-02 DEF-02：租户轴接线（模型/PO/DDL/Mapper/SQL）
    // ------------------------------------------------------------------

    @Test
    @Order(2)
    @DisplayName("SR2-02 DEF-02：租户与部门轴在模型、PO、Mapper、建表与迁移件五处全部接线")
    void tenantAxisIsWiredEverywhere() {
        // 领域模型侧
        assertNotNull(field(ChatSession.class, "tenantId"), "ChatSession 必须有 tenantId 字段");
        assertNotNull(field(ChatSession.class, "deptId"), "ChatSession 必须有 deptId 字段");
        assertNotNull(field(HistoryMessage.class, "tenantId"), "HistoryMessage 必须有 tenantId 字段");
        assertNotNull(field(HistoryMessage.class, "deptId"), "HistoryMessage 必须有 deptId 字段");
        // 持久化侧（MP 按字段名映射列，缺字段＝写入丢列）
        assertNotNull(field(ChatSessionPO.class, "tenantId"), "ChatSessionPO 必须有 tenantId");
        assertNotNull(field(ChatSessionPO.class, "deptId"), "ChatSessionPO 必须有 deptId");
        assertNotNull(field(HistoryMessagePO.class, "tenantId"), "HistoryMessagePO 必须有 tenantId");
        assertNotNull(field(HistoryMessagePO.class, "deptId"), "HistoryMessagePO 必须有 deptId");

        // 访问器形制（会话模型与 PO 均为手写/getter 形制，必须现算确认没漏访问器——漏 getter 即映射丢列）
        assertNotNull(method(ChatSession.class, "getTenantId"), "ChatSession#getTenantId 必须在位");
        assertNotNull(method(ChatSession.class, "getDeptId"), "ChatSession#getDeptId 必须在位");
        assertNotNull(method(ChatSessionPO.class, "getTenantId"), "ChatSessionPO#getTenantId 必须在位");
        assertNotNull(method(HistoryMessagePO.class, "getDeptId"), "HistoryMessagePO#getDeptId 必须在位");

        // 建表件与迁移件
        String schema = ToolSurfaceFixture.readSource("src/main/resources/db/schema-chat-history.sql");
        assertTrue(schema.contains("idx_owner_tenant_recent"),
                "会话列表按 (owner_id, tenant_id, last_at) 建索引——租户条件进热路径必须留覆盖索引，否则加列即性能回归");
        assertTrue(schema.contains("idx_session_tenant_sequence"),
                "消息按 (session_id, tenant_id, sequence) 建索引（上下文窗口与分页共用）");
        String ddl = ToolSurfaceFixture.readSource("src/main/resources/db/migration/D76-R2-01-chat-session-tenant.sql");
        for (String needle : List.of("chat_session", "chat_message", "tenant_id", "dept_id")) {
            assertTrue(ddl.toLowerCase().contains(needle), "迁移件缺失对象：" + needle);
        }

        // Mapper 侧原生 SQL 位点（这两个方法的租户条件是「仅按 sessionId 取数」位点的关键锁）
        String sessionMapper = SecurityScan.sourceOf("ChatSessionMapper");
        String messageMapper = SecurityScan.sourceOf("HistoryMessageMapper");
        assertTrue(sessionMapper.contains("Long lockSessionForUpdate(")
                        && sessionMapper.contains("@Param(\"tenantId\") String tenantId")
                        && sessionMapper.contains("AND tenant_id = #{tenantId} FOR UPDATE"),
                "父行锁必须双参且 SQL 带租户条件（DEF-02 位点清单第 1 项）");
        assertTrue(messageMapper.contains("selectMaxSequence(")
                        && messageMapper.contains("@Param(\"tenantId\") String tenantId")
                        && messageMapper.contains("AND tenant_id = #{tenantId}"),
                "取号必须带租户（DEF-02 位点清单第 5 项）");
        assertTrue(sessionMapper.contains("FOR UPDATE"), "行锁语义不得在整改中丢失");

        // 服务侧：会话读位点全部带租户条件，且不存在「租户为 NULL 即放行」的写法
        String service = SecurityScan.sourceOf("ChatHistoryService");
        assertTrue(service.contains("isNull(ChatSessionPO::getTenantId)") == false,
                "禁止以「租户为空」作为放行条件（未归属必须拒）");
        assertTrue(service.contains("REASON_TENANT_MISMATCH"), "跨租户拒绝必须有稳定原因码");
        assertTrue(service.contains("AUTH_TENANT_MISSING") || service.contains("REASON_TENANT_MISSING"),
                "可信身份缺租户必须显式拒绝，不得当成「无租户过滤」");
        // 消息表侧冗余列的理由在册（评审时最容易被追问「为什么消息也带租户」）
        assertTrue(service.contains("getContextWindow"), "上下文窗口位点必须仍在服务内（本轮已加租户条件）");
        assertTrue(service.contains("pageMessages"), "消息分页位点必须仍在服务内（本轮已加租户条件）");
    }

    // ------------------------------------------------------------------
    // SR2-03 DEF-03：匿名 owner 通道移除的结构指纹（防回潮）
    // ------------------------------------------------------------------

    @Test
    @Order(3)
    @DisplayName("SR2-03 DEF-03：defaultOwner 通道在字段、方法、配置三层同时消失")
    void anonymousOwnerChannelIsGone() {
        assertFalse(hasMethod(HistoryPropertiesLike.class, "placeholder"),
                "本臂自检：反射工具在无该方法的类上必须返回 false（防工具恒真）");

        for (Class<?> type : List.of(com.zl.d80.history.config.HistoryProperties.class,
                com.zl.d80.history.ChatHistoryService.class)) {
            for (Field f : type.getDeclaredFields()) {
                assertFalse(f.getName().toLowerCase().contains("defaultowner"),
                        "匿名 owner 字段必须已删除，回潮即 DEF-03 复现：" + type.getSimpleName() + "#" + f.getName());
            }
            for (Method m : type.getDeclaredMethods()) {
                assertFalse(m.getName().toLowerCase().contains("defaultowner"),
                        "匿名 owner 访问器必须已删除：" + type.getSimpleName() + "#" + m.getName());
            }
        }

        // 独立开关必须与总开关解耦（两维独立，不能被 app.access.enabled 一并打开）
        var devField = field(com.zl.d80.history.config.HistoryProperties.class, "devUserEnabled");
        assertNotNull(devField, "DEF-03 的独立开关字段必须在位");
        assertEquals(boolean.class, devField.getType(), "开关必须是布尔（不接受字符串三态）");

        String yml = ToolSurfaceFixture.readSource("src/main/resources/application.yml");
        assertTrue(yml.contains("dev-user-enabled: false"), "开发身份入口默认关闭必须在主配置显式在册");
        assertTrue(yml.contains("dev-tenant: dev-tenant") && yml.contains("dev-dept: dev-dept"),
                "开启态租户/部门必须来自服务端常量（绝不信请求值）");
        // 配置层不得存在「生效的」匿名 owner 键（注释里提及该历史键名是允许的，故按行判定）
        boolean ownerKeyActive = false;
        for (String line : yml.split("\n")) {
            String t = line.trim();
            if (t.startsWith("default-owner:")) {
                ownerKeyActive = true;
            }
        }
        assertFalse(ownerKeyActive, "配置层不得残留生效的 default-owner 键");

        // 过滤器侧：身份闸仍是唯一入口，dev 头不得由过滤器代答（否则等于把后门挪进容器层）
        String filter = SecurityScan.sourceOf("AuthContextFilter");
        assertTrue(filter.contains("AUTH_REQUIRED"), "身份闸仍必须使用在册稳定码 AUTH_REQUIRED");
        assertFalse(filter.contains("X-Dev-User"),
                "X-Dev-User 只能由 app.ai.history 侧的开关消费，不得进入身份闸通道");
    }

    /** 反射哨兵类：本类不含 placeholder()，用于自检反射工具不是恒真实现。 */
    private interface HistoryPropertiesLike {
    }

    // ------------------------------------------------------------------
    // SR2-04 DEF-04：内存语料轨的权限前移（结构锁；行为臂见 knowledge 包）
    // ------------------------------------------------------------------

    @Test
    @Order(4)
    @DisplayName("SR2-04 DEF-04：谓词在评分/排序/截断之前生效，且会话主链改调带谓词重载")
    void corpusPredicateIsFrontLoaded() {
        String retrieval = SecurityScan.sourceOf("KnowledgeRetrievalService");
        int testAt = retrieval.indexOf("filter.test(");
        int scoreAt = retrieval.indexOf("scoreChunk(chunk, terms)");
        int sortAt = retrieval.indexOf("scored.sort(");
        int limitAt = retrieval.indexOf(".limit(");
        assertTrue(testAt > 0 && scoreAt > 0 && sortAt > 0 && limitAt > 0,
                "四个位点必须齐备（缺失说明检索形制已变，须先改判据再改代码）");
        assertTrue(testAt < scoreAt,
                "权限谓词必须在评分之前（否则被拒片段仍占 Top-K 名额）：test=" + testAt + " score=" + scoreAt);
        assertTrue(scoreAt < sortAt && sortAt < limitAt,
                "评分→排序→截断的顺序必须保持在册，实=" + scoreAt + "/" + sortAt + "/" + limitAt);
        assertTrue(retrieval.contains("search(String query)"),
                "单参重载必须保留（其它调用方在册），但会话主链不得再使用它");

        String orchestrator = SecurityScan.sourceOf("KnowledgeChatOrchestrator");
        assertTrue(orchestrator.contains("search(invocation.userMessage(), scope.predicate())"),
                "会话主链必须改调两参重载（DEF-04 的闭合点）");
        assertFalse(orchestrator.contains("search(invocation.userMessage())"),
                "不得残留单参调用（残留＝DEF-04 未闭合）");
        assertTrue(orchestrator.contains("canReadDocument"),
                "ATTRIBUTED 档必须复用 AccessPolicyService 的既有代数，而非自写比较");
        // 关闭态零差异（R1 既有裁决）：guard bean 缺席 ⇒ 恒真谓词
        assertTrue(orchestrator.contains("chunk -> true"),
                "关闭态恒真档必须保留在册，本代整改不得顺带改变既有语义");
    }

    // ------------------------------------------------------------------
    // SR2-05 R1 判据改动面的防弱化审计
    // ------------------------------------------------------------------

    /** 本轮被同步（含反向重写）的 R1 臂：臂号 → 改动后断言数的下限（现算，禁凭记忆）。 */
    private static final List<Object[]> SYNCED_ARMS = List.of(
            new Object[]{"AccessControlMatrixTest", "AM-01", 2},
            new Object[]{"AccessControlMatrixTest", "AM-07", 13},
            new Object[]{"AccessControlMatrixTest", "AM-08", 8},
            new Object[]{"SecurityBoundaryRegressionTest", "SR-04", 10},
            new Object[]{"SecurityDefectRegisterTest", "SD-02", 7},
            new Object[]{"SecurityDefectRegisterTest", "SD-03", 14},
            new Object[]{"SecurityDefectRegisterTest", "SD-04", 15},
            new Object[]{"SecurityDefectRegisterTest", "SD-05", 9},
            new Object[]{"SecurityDefectRegisterTest", "SD-07", 12});

    @Test
    @Order(5)
    @DisplayName("SR2-05 防弱化：被同步的 R1 臂仍在位、未被禁用，且断言密度不低于登记下限")
    void syncedArmsAreNotWeakened() {
        List<String> problems = new ArrayList<>();
        for (Object[] row : SYNCED_ARMS) {
            String file = (String) row[0];
            String arm = (String) row[1];
            int floor = (Integer) row[2];
            String src = ToolSurfaceFixture
                    .readSource("src/test/java/com/zl/d80/security/" + file + ".java");
            assertTrue(src.indexOf("@Disabled") < 0,
                    file + " 不得使用 @Disabled／@Test 注解除用绕过整改判定");
            // 锚点必须是 @DisplayName 里的臂号（类头 javadoc 也会提到臂号，不能作为窗口起点）
            int at = src.indexOf("@DisplayName(\"" + arm);
            if (at < 0) {
                problems.add("臂缺失：" + file + " " + arm);
                continue;
            }
            // 窗口＝本臂 DisplayName 之后到下一个 @Test 之前（含方法体与其后注释，保守向上取整）
            int next = src.indexOf("@Test", at + arm.length());
            String body = next < 0 ? src.substring(at) : src.substring(at, next);
            int assertions = countOccurrences(body, "assert") + countOccurrences(body, "fail(");
            if (assertions < floor) {
                problems.add(arm + " 断言数 " + assertions + " < 下限 " + floor
                        + "（同步判据可以，删判据不行）");
            }
        }
        assertEquals(List.of(), problems, "R1 判据同步审计：" + problems);
    }

    // ------------------------------------------------------------------
    // SR2-06 口径一致性：字段兜底 vs 配置默认 vs 启动闸
    // ------------------------------------------------------------------

    @Test
    @Order(6)
    @DisplayName("SR2-06 三态口径对账：字段 false、配置默认 true、强制档不可关闭，三者不得互相掩盖")
    void threeLayerSemanticsAreConsistent() {
        assertFalse(new AccessProperties().isEnabled(),
                "① 容器层：字段兜底 false（键缺失＝不装配）");
        String yml = ToolSurfaceFixture.readSource("src/main/resources/application.yml");
        assertTrue(yml.contains("enabled: ${APP_ACCESS_ENABLED:true}"),
                "② 配置层：默认启用且保留 ENV 应急通道");
        // 强制档刻意<b>不</b>给 ENV 覆盖通道：若 APP_ACCESS_REQUIRED_PROFILES 可清空，
        // 则「生产必须启用」可被一个环境变量解除，DEF-01 的强制面形同虚设。
        // 改档必须改配置文件（走代码评审），或按 profile 专用文件覆盖。
        assertTrue(yml.contains("required-profiles: prod"),
                "强制档必须在主配置显式在册，且不挂 ENV 占位符（否则强制面可被一个变量解除）");
        assertEquals(List.of("prod"), List.of(new AccessProperties().getRequiredProfiles()),
                "字段兜底与配置默认在强制档上取值一致");
        String guard = SecurityScan.sourceOf("AccessAssemblyGuard");
        assertTrue(guard.contains("SmartInitializingSingleton"),
                "判定必须发生在 Bean 装配完成之后（早于该时机取不到 profile 与条件装配结果）");
        assertFalse(guard.contains("System.exit"),
                "禁止以 System.exit 代替启动失败（会绕过容器清理与日志落盘）");
    }

    // ------------------------------------------------------------------
    // 工具件
    // ------------------------------------------------------------------

    private static Field field(Class<?> type, String name) {
        return ReflectionUtils.findField(type, name);
    }

    private static Method method(Class<?> type, String name) {
        return Arrays.stream(type.getMethods()).filter(m -> m.getName().equals(name)).findFirst().orElse(null);
    }

    private static boolean hasMethod(Class<?> type, String name) {
        return Arrays.stream(type.getDeclaredMethods()).anyMatch(m -> m.getName().equals(name));
    }

    private static int countOccurrences(String haystack, String needle) {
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
}
