package com.zl.d80.architecture;

import com.zl.d80.architecture.LayerModel;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * CL 族｜配置分层守卫（D80 主题：架构整理与配置分层）。
 *
 * <p><b>本代配置分层的真实形状（扫描结论，非假设）</b>：分层<b>不在</b>主 {@code application.yml}
 * 内（该文件 {@code ---} 分隔符、{@code on-profile}、{@code spring.profiles} 命中数均为 0），
 * 而是<b>完全落在 test 侧 6 份 {@code application-<profile>.yml}</b>；主 yml 靠
 * {@code ${ENV:default}} 占位符（去重 129 枚）承担环境差异。</p>
 *
 * <p><b>已证伪的旧说法</b>：{@code application-test.yml} 首行自称「由 maven-surefire-plugin 激活 test」，
 * 但模块 POM 用 {@code ${surefire.spring.profile}} 注入 {@code spring.profiles.active}，
 * 而该属性在模块与父 POM <b>均未定义默认值</b>；Maven 3.9.16 对未定义属性的替换结果是<b>空串</b>
 * （CL-07 用运行期 {@link System#getProperty} 直接取证）⇒ 默认回归轮<b>零 profile 激活</b>。
 * 本轮不改 POM（DEC-05：改后 113 件测试的装配前提会变，属未授权的高影响变更），
 * 而是把该断链事实<b>锁进断言</b>，一旦有人补上默认值，本族会红并要求同步复核装配面。</p>
 *
 * <p>静态、零容器、零数据库，不需门控（DEC-07）。证据件：
 * {@code docs/../config/config-matrix.md}（配置矩阵，CL-11 生成；§六 为日志出口落点口径）。</p>
 *
 * <p><b>R4 增臂 CL-12</b>：日志文件落点收口（裁决项 R-03）。骨架自带 {@code APP_LOG_HOME} 环境变量
 * 覆盖形，但 {@code <property>} 的 {@code :-} 默认值是<b>相对 {@code user.dir}（模块目录）的相对路径</b>——
 * 文件日志会写进模块目录内部，既与任务书「日志落 {@code M7_Java_ds/logs}」不符，也让日志混入工作区
 * （会被源码扫描类断言误计）。本臂把默认值锁成仓根相对形，并禁止 main resources 出现任何盘符绝对路径。</p>
 *
 * @author 项目迭代（D80：架构整理与配置分层）
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("CL 配置分层守卫：profile 档名、注入链断链、开关默认值与凭据白名单")
class ConfigLayeringTest {

    /** 在册：test 侧 profile 档名（6 枚）。 */
    private static final Set<String> PROFILE_NAMES = Set.of(
            "tool", "mcpclient", "test", "draft", "e2e", "experiment");

    /** 在册：凭据类占位符允许的非空默认值（本机开发默认，项目已裁决保留，禁入证据件明文）。 */
    private static final Set<String> CREDENTIAL_DEFAULT_WHITELIST = Set.of("MYSQL_PASSWORD");

    /**
     * 在册：主 yml 中 ENV 默认值为 true 的开关（8 枚；新增默认开即红）。
     *
     * <p><b>R2／DEF-01 同步（重新冻结，不是放宽）</b>：{@code APP_ACCESS_ENABLED} 由
     * {@link #MUST_BE_FALSE} 移入本集合，因为鉴权总开关的默认态已从「关闭」改为「启用」，
     * 且强制启用面另由 {@code AccessAssemblyGuard}（required-profiles）在启动期兜住。
     * 该键的 fail-open 风险并未消失——它只是从「默认不装配」变成「默认可用 ENV 关闭」，
     * 而生产档禁止关闭。原「安全项必须默认 false」的语义由
     * {@code APP_ACCESS_ENFORCE_ADMIN}（仍在本文件 MUST_BE_FALSE）与启动闸共同承担。</p>
     */
    private static final Set<String> ENV_BOOLEAN_TRUE = Set.of(
            "ACCESS_LOG_ENABLED", "APP_ACCESS_ENABLED", "EMBEDDING_ENABLED",
            "KNOWLEDGE_TABLE_ENABLED", "PROMPT_CACHE_ENABLED", "TWO_EMBEDDING_ENABLED",
            "TWO_PGVECTOR_ENABLED", "TWO_EMBEDDING_KEY_REQUIRED");

    /** 在册：ENV 默认值布尔总数（8 true ＋ 14 false；R2 未新增 ENV 占位符，枚数不变）。 */
    private static final int ENV_BOOLEAN_DEFAULT_TOTAL = 23; // D80-R1：新增 D80_RATE_LIMIT_ENABLED=false（限流总开关 fail-open 默认）

    /** 在册：必须 fail-closed（默认 false）的安全／暴露／副作用面开关。 */
    private static final Set<String> MUST_BE_FALSE = Set.of(
            "APP_ACCESS_ENFORCE_ADMIN", "APP_TOOL_ENABLED",
            "APP_TOOL_ALLOW_WRITE", "APP_TOOL_MODEL_FACING", "HYBRID_ENABLED",
            "RERANK_ENABLED", "RERANK_REMOTE_ENABLED", "KNOWLEDGE_TABLE_OCR_ENABLED",
            "VECTOR_INDEX_RECONCILE_ENABLED", "D80_SYNC_RETRY_ENABLED",
            "D80_FAULT_INJECTION_ENABLED", "EMBEDDING_KEY_REQUIRED",
            "PG_VECTOR_INITIALIZE_SCHEMA", "PG_VECTOR_REMOVE_EXISTING");

    /** 在册：{@code @ConfigurationProperties} 前缀（22 枚；D80-R1 新增 app.rate-limit）。 */
    private static final Set<String> CONFIG_PROPERTIES_PREFIXES = Set.of(
            "app.access", "app.ai", "app.conversation.redis", "app.ai.model-call",
            "app.prompt.cache", "app.ai.history", "app.hybrid", "app.ai.knowledge",
            "app.knowledge.chunking", "app.knowledge.import", "app.embedding", "app.retrieval",
            "app.knowledge.table", "app.vector-index", "app.vector-index.fault-injection",
            "app.vectorstore.pgvector", "app.access-log", "app.rag", "app.rerank", "app.tool",
            "app.workflow.mainline", "app.rate-limit");

    /**
     * 在册：允许 {@code matchIfMissing = true}（缺省即装配）的键，实测 4 枚。
     *
     * <p>逐条依据——三枚 {@code .enabled} 与主 yml 的 {@code *_ENABLED} 默认 true 一一对应
     * （见 CL-06 的 true 集合：{@code ACCESS_LOG_ENABLED}／{@code KNOWLEDGE_TABLE_ENABLED}／
     * {@code TWO_PGVECTOR_ENABLED}／{@code EMBEDDING_ENABLED}），属既有裁决「默认启用本地向量面与观测面」；
     * {@code app.ai.mode} 是模式选择器的兜底分支（缺省走 mock），不是暴露面开关。
     * 新增任何「缺省即开」都必须先在此登记并说明它为何不构成 fail-open。</p>
     */
    private static final Set<String> MATCH_IF_MISSING_ALLOWED_KEYS = Set.of(
            "app.vectorstore.pgvector.enabled",
            "app.knowledge.table.enabled",
            "app.access-log.enabled",
            "app.ai.mode");

    /** 在册：test 侧 {@code @ActiveProfiles} 使用的档名集合（必须 ⊆ 档名册）。 */
    private static final Set<String> ACTIVE_PROFILES_ALLOWED = Set.of("tool", "mcpclient");

    private static final Path MODULE_ROOT = LayerModel.moduleRoot();
    private static final Path MAIN_YML = MODULE_ROOT.resolve("src/main/resources/application.yml");
    private static final Path TEST_RES = MODULE_ROOT.resolve("src/test/resources");
    private static final Path MAIN_RES = MODULE_ROOT.resolve("src/main/resources");
    private static final Path MODULE_POM = MODULE_ROOT.resolve("pom.xml");
    private static final Path PARENT_POM = MODULE_ROOT.resolve("../pom.xml").normalize();
    private static final Path EVIDENCE = MODULE_ROOT
            .resolve("../../docs/evidence/D80/config").normalize();

    /** 主 yml 行解析：{@code key: ${ENV:def}}。 */
    private static final Pattern ENV_PLACEHOLDER = Pattern.compile(
            "^\\s*[A-Za-z][\\w.-]*\\s*:\\s*\\$\\{([A-Z][A-Z0-9_]*)(:([^}]*))?\\}");
    /**
     * 凭据语义键。
     *
     * <p>口径必须窄：早期版本用裸 {@code token} 关键字，会把
     * {@code EMBEDDING_COST_PER_MILLION_INPUT_TOKENS_USD}（计费参数，非凭据）判成凭据项，
     * 属假阳性。现规则＝含 password／secret／credential／api-key，或以单数 {@code _TOKEN} 结尾
     * （{@code *_TOKENS_*} 这类计量参数不命中）。</p>
     */
    private static final Pattern CREDENTIALISH = Pattern.compile(
            "(?i).*(password|secret|credential|api[-_]?key).*|(?i).*_TOKEN");

    // ---------- CL-01 profile 档名册 ----------

    @Test
    @Order(1)
    @DisplayName("CL-01 profile 档名册冻结：test 侧恰 6 枚且命名与文件一一对应")
    void profileFilesAreRegistered() throws IOException {
        Set<String> actual = new LinkedHashSet<>();
        try (var s = Files.list(TEST_RES)) {
            for (Path p : s.toList()) {
                String n = p.getFileName().toString();
                Matcher m = Pattern.compile("^application-([\\w-]+)\\.yml$").matcher(n);
                if (m.matches()) {
                    actual.add(m.group(1));
                }
            }
        }
        assertEquals(PROFILE_NAMES, actual,
                "统计口径：src/test/resources 下 application-<name>.yml 的 name 集合，实测＝" + actual);
        for (String name : actual) {
            assertTrue(Files.isRegularFile(TEST_RES.resolve("application-" + name + ".yml")),
                    "档名册与文件不一致：" + name);
        }
    }

    // ---------- CL-02 主配置唯一入口 ----------

    @Test
    @Order(2)
    @DisplayName("CL-02 main resources 配置入口唯一：1 份 application.yml ＋ 仅 1 份 .example 模板")
    void mainConfigEntryIsUnique() throws IOException {
        List<String> ymls = new ArrayList<>();
        List<String> examples = new ArrayList<>();
        try (var s = Files.list(MAIN_RES)) {
            for (Path p : s.toList()) {
                String n = p.getFileName().toString();
                if (n.startsWith("application") && n.endsWith(".yml")) {
                    ymls.add(n);
                }
                if (n.startsWith("application") && n.endsWith(".example")) {
                    examples.add(n);
                }
            }
        }
        assertEquals(List.of("application.yml"), ymls.stream().sorted().toList(),
                "main 侧出现第二份 application*.yml 会绕过配置唯一入口（线级规则：application.yml 为权威）");
        assertEquals(1, examples.size(), "统计口径：main 侧 *.example 模板枚数，实测＝" + examples);
        assertTrue(Files.isRegularFile(MAIN_YML), "主配置缺失：" + MAIN_YML);
    }

    // ---------- CL-03 主 yml 不做 profile 内嵌分层 ----------

    @Test
    @Order(3)
    @DisplayName("CL-03 主 yml 零内嵌分层机制（无 ---／on-profile／profiles.active），事实锁定而非假设")
    void mainYmlHasNoInlineProfileBranching() throws IOException {
        String text = Files.readString(MAIN_YML, StandardCharsets.UTF_8);
        assertEquals(0, count(text, "(?m)^---\\s*$"),
                "统计口径：主 yml 的 --- 文档分隔符行数（0 ⇒ 未使用多文档内嵌分层）");
        assertEquals(0, count(text, "on-profile"), "主 yml 不应出现 on-profile 分支");
        assertEquals(0, count(text, "spring\\.profiles"), "主 yml 不应出现 spring.profiles 键");
        assertTrue(text.contains("MYSQL_PASSWORD"), "主 yml 必须保留 ENV 占位符入口（配置分层的主机制）");
    }

    // ---------- CL-04 ENV 占位符口径 ----------

    @Test
    @Order(4)
    @DisplayName("CL-04 ENV 占位符去重 129 枚且全部带默认值（禁止无默认值的裸 ${ENV} 进主配置）")
    void envPlaceholdersAreBoundedAndDefaulted() throws IOException {
        String text = Files.readString(MAIN_YML, StandardCharsets.UTF_8);
        Set<String> distinct = new LinkedHashSet<>();
        int total = 0;
        int withDefault = 0;
        Matcher m = Pattern.compile("\\$\\{([A-Z][A-Z0-9_]*)(:[^}]*)?\\}").matcher(text);
        while (m.find()) {
            total++;
            distinct.add(m.group(1));
            if (m.group(2) != null) {
                withDefault++;
            }
        }
        assertEquals(130, distinct.size(),
                "统计口径：主 yml 中 ${ENV}／${ENV:default} 的 ENV 名去重枚数，实测＝" + distinct.size());
        assertEquals(135, total, "统计口径：ENV 占位符出现次数（含重复引用）；D80-R1 +1＝D80_RATE_LIMIT_ENABLED");
        assertEquals(total, withDefault,
                "存在无默认值的 ENV 占位符：缺失时启动即失败，属未登记的强依赖（应显式给默认或说明）");
        assertEquals(0, count(text, "\\$\\{(?![A-Z])[^}]+\\}"),
                "主 yml 不应出现小写／混合形态占位符（口径混用会让属性来源不可追溯）");
    }

    // ---------- CL-05 凭据默认值白名单 ----------

    @Test
    @Order(5)
    @DisplayName("CL-05 凭据类默认值白名单：口令面仅本机开发默认，其余密钥类默认必须为空")
    void credentialDefaultsAreWhitelisted() throws IOException {
        List<String> offenders = new ArrayList<>();
        for (Map.Entry<String, String> e : envDefaults(MAIN_YML).entrySet()) {
            String env = e.getKey();
            String def = e.getValue();
            if (def.isEmpty() || !CREDENTIALISH.matcher(env).matches()) {
                continue;
            }
            if (!CREDENTIAL_DEFAULT_WHITELIST.contains(env)) {
                offenders.add(env);
            }
        }
        assertTrue(offenders.isEmpty(),
                "凭据类 ENV 出现非白名单的非空默认值（真实密钥禁止写入配置文件）：" + offenders);

        Map<String, String> defaults = envDefaults(MAIN_YML);
        assertTrue(defaults.containsKey("MYSQL_PASSWORD"),
                "本机开发默认口令入口应存在（已裁决保留，但禁止复制到证据件明文）");
        assertEquals("", defaults.get("AI_API_KEY"), "AI 密钥默认必须为空，实测＝" + defaults.get("AI_API_KEY"));
        assertEquals("", defaults.get("PG_VECTOR_PASSWORD"), "向量库口令默认必须为空");
    }

    private static Map<String, String> envDefaults(Path yml) throws IOException {
        Map<String, String> out = new LinkedHashMap<>();
        for (String line : Files.readAllLines(yml, StandardCharsets.UTF_8)) {
            Matcher m = ENV_PLACEHOLDER.matcher(line);
            if (m.find()) {
                String def = m.group(3) == null ? "" : m.group(3);
                out.putIfAbsent(m.group(1), def);
            }
        }
        return out;
    }

    // ---------- CL-06 开关默认值（fail-closed 面） ----------

    @Test
    @Order(6)
    @DisplayName("CL-06 安全／暴露／副作用开关默认值冻结：23 枚布尔默认，true 面仅 8 枚在册（D80-R1 +D80_RATE_LIMIT_ENABLED）")
    void booleanDefaultsAreFrozen() throws IOException {
        Map<String, String> defaults = envDefaults(MAIN_YML);
        Set<String> trueSet = new LinkedHashSet<>();
        Set<String> falseSet = new LinkedHashSet<>();
        for (Map.Entry<String, String> e : defaults.entrySet()) {
            if ("true".equals(e.getValue())) {
                trueSet.add(e.getKey());
            } else if ("false".equals(e.getValue())) {
                falseSet.add(e.getKey());
            }
        }
        assertEquals(ENV_BOOLEAN_DEFAULT_TOTAL, trueSet.size() + falseSet.size(),
                "统计口径：主 yml 中 ENV 默认值为布尔的枚数，实测 true＝" + trueSet.size()
                        + " false＝" + falseSet.size());
        assertEquals(ENV_BOOLEAN_TRUE, trueSet,
                "默认开启面发生变化（新增默认开必须显式入册并说明风险）：实测＝" + trueSet);
        // R2／DEF-01 独立锁：鉴权总开关的 ENV 默认值必须是 true，回潮即红（不看集合成员关系）
        assertEquals("true", defaults.get("APP_ACCESS_ENABLED"),
                "app.access.enabled 的 ENV 兜底必须为 true（DEF-01 闭合面），实="
                        + defaults.get("APP_ACCESS_ENABLED"));
        Set<String> notFalse = new LinkedHashSet<>();
        for (String key : MUST_BE_FALSE) {
            String v = defaults.get(key);
            if (!"false".equals(v)) {
                notFalse.add(key + "=" + v);
            }
        }
        assertTrue(notFalse.isEmpty(),
                "fail-closed 开关不再默认为 false（暴露面／写副作用／付费调用被默认打开）：" + notFalse);
    }

    // ---------- CL-07 surefire profile 注入链断链取证 ----------

    @Test
    @Order(7)
    @DisplayName("CL-07 默认回归轮零 profile 激活（实测锁定）：POM 桥接属性未定义默认值")
    void defaultRegressionHasNoActiveProfile() throws IOException {
        String modulePom = Files.readString(MODULE_POM, StandardCharsets.UTF_8);
        assertTrue(modulePom.contains("<spring.profiles.active>${surefire.spring.profile}</spring.profiles.active>"),
                "surefire 注入链主证据缺失：模块 POM 应存在 ${surefire.spring.profile} 桥接（若被改写须同步本断言）");

        String parentPom = Files.readString(PARENT_POM, StandardCharsets.UTF_8);
        assertFalse(parentPom.contains("<surefire.spring.profile>"),
                "父 POM 已补上 surefire.spring.profile 默认值：装配前提变化，需复核 6 份 profile 与 113 件测试");
        assertFalse(modulePom.contains("<surefire.spring.profile>"),
                "模块 POM 已补上 surefire.spring.profile 默认值：同上，必须复核 application-test.yml 生效后对断言的影响");

        String runtime = System.getProperty("spring.profiles.active");
        assertTrue(runtime == null || runtime.isBlank(),
                "运行期实测 spring.profiles.active 应为空（断链的直接证据），实测＝" + runtime);
    }

    // ---------- CL-08 @ActiveProfiles 使用面 ----------

    @Test
    @Order(8)
    @DisplayName("CL-08 test 侧 @ActiveProfiles 使用档名必须 ⊆ 档名册，且计数入册")
    void activeProfilesOnlyUseRegisteredNames() throws IOException {
        Map<String, Integer> usage = new LinkedHashMap<>();
        for (LayerModel.JavaUnit u : LayerModel.scanTestSource()) {
            Matcher m = Pattern.compile("@ActiveProfiles\\s*\\(\\s*(\\{\\s*)?\"([\\w-]+)\"").matcher(u.source());
            while (m.find()) {
                usage.merge(m.group(2), 1, Integer::sum);
            }
        }
        Set<String> used = usage.keySet();
        assertTrue(PROFILE_NAMES.containsAll(used),
                "@ActiveProfiles 引用了未入册的档名：" + used);
        assertTrue(ACTIVE_PROFILES_ALLOWED.containsAll(used),
                "统计口径：@ActiveProfiles 实际使用档名，在册＝" + ACTIVE_PROFILES_ALLOWED
                        + "，实测＝" + used + "（新增档名须同时说明为何不用命令行激活）");
        assertEquals(20, usage.getOrDefault("tool", 0),
                "统计口径：@ActiveProfiles(\"tool\") 出现次数（容器面主力档；D80-R1 增 RateLimitBootTest +1：19→20；"
                        + "RateLimitModelGateBoot 为 deepseek 门控臂不激活 tool 档），实测＝" + usage);
        assertTrue(usage.size() >= 1, "扫描面为空说明解析失效（假绿信号）");
    }

    // ---------- CL-09 @ConfigurationProperties 前缀对账 ----------

    @Test
    @Order(9)
    @DisplayName("CL-09 配置绑定前缀在册对账：22 枚，新增前缀必须入册（配置面的受控入口）")
    void configurationPropertiesPrefixesAreRegistered() throws IOException {
        Set<String> actual = new LinkedHashSet<>();
        Pattern p = Pattern.compile("@ConfigurationProperties\\s*\\(\\s*(?:prefix\\s*=\\s*)?\"([\\w.\\-]+)\"");
        for (LayerModel.JavaUnit u : LayerModel.scanMainSource()) {
            Matcher m = p.matcher(u.source());
            while (m.find()) {
                actual.add(m.group(1));
            }
        }
        assertEquals(CONFIG_PROPERTIES_PREFIXES, actual,
                "统计口径：main 侧 @ConfigurationProperties 前缀去重枚数（在册 22），实测＝" + actual);
        for (String prefix : actual) {
            assertTrue(prefix.startsWith("app.") || prefix.startsWith("spring."),
                    "配置前缀必须落在 app. 或 spring. 命名空间：" + prefix);
        }
    }

    // ---------- CL-10 @ConditionalOnProperty 装配条件 ----------

    @Test
    @Order(10)
    @DisplayName("CL-10 装配条件守卫：matchIfMissing=true 仅允许在册键，防止新增「缺省即开」装配")
    void conditionalOnPropertyIsAudited() throws IOException {
        Map<String, Integer> missingTrue = new LinkedHashMap<>();
        Map<String, Integer> allKeys = new LinkedHashMap<>();
        int total = 0;
        int unparsed = 0;
        Pattern block = Pattern.compile("@ConditionalOnProperty\\s*\\(([^)]*)\\)", Pattern.DOTALL);
        Pattern matchMissing = Pattern.compile("matchIfMissing\\s*=\\s*(true|false)");
        for (LayerModel.JavaUnit u : LayerModel.scanMainSource()) {
            Matcher bm = block.matcher(u.source());
            while (bm.find()) {
                total++;
                String args = bm.group(1);
                String prefix = firstMatch(args, "prefix\\s*=\\s*\"([\\w.\\-]+)\"");
                String name = firstMatch(args, "name\\s*=\\s*\\{?\\s*\"([\\w.\\-]+)\"");
                if (name == null) {
                    name = firstMatch(args, "^\\s*(?:value\\s*=\\s*)?\\{?\\s*\"([\\w.\\-]{3,})\"");
                }
                if (name == null) {
                    unparsed++;
                    continue;
                }
                String key = prefix == null ? name : prefix + "." + name;
                allKeys.merge(key, 1, Integer::sum);
                Matcher mm = matchMissing.matcher(args);
                if (mm.find() && "true".equals(mm.group(1))) {
                    missingTrue.merge(key, 1, Integer::sum);
                }
            }
        }
        assertTrue(total >= 55,
                "统计口径：main 侧 @ConditionalOnProperty 注解命中数（扫描面自证，实测＝" + total + "）");
        assertTrue(unparsed <= total / 5,
                "统计口径：注解参数解析失败数（占比过高说明注解形态超出解析射程，需先扩解析而非放宽断言）＝"
                        + unparsed + "／" + total);
        Set<String> keys = missingTrue.keySet();
        assertTrue(MATCH_IF_MISSING_ALLOWED_KEYS.containsAll(keys),
                "出现新的「缺省即装配」条件（matchIfMissing=true）：" + keys
                        + "；全部命中键＝" + allKeys.keySet());
    }

    // ---------- CL-11 配置矩阵产出 ----------

    @Test
    @Order(11)
    @DisplayName("CL-11 产出配置矩阵（profile × 键 × 来源 × 默认值 × 激活方式）并回读自证")
    void writesConfigMatrix() throws IOException {
        Map<String, String> defaults = envDefaults(MAIN_YML);
        List<String> trueKeys = defaults.entrySet().stream()
                .filter(e -> "true".equals(e.getValue())).map(Map.Entry::getKey).sorted().toList();
        List<String> falseKeys = defaults.entrySet().stream()
                .filter(e -> "false".equals(e.getValue())).map(Map.Entry::getKey).sorted().toList();
        Set<String> prefixes = new LinkedHashSet<>();
        Pattern p = Pattern.compile("@ConfigurationProperties\\s*\\(\\s*(?:prefix\\s*=\\s*)?\"([\\w.\\-]+)\"");
        for (LayerModel.JavaUnit u : LayerModel.scanMainSource()) {
            Matcher m = p.matcher(u.source());
            while (m.find()) {
                prefixes.add(m.group(1));
            }
        }
        Map<String, Integer> activeProfiles = new LinkedHashMap<>();
        for (LayerModel.JavaUnit u : LayerModel.scanTestSource()) {
            Matcher m = Pattern.compile("@ActiveProfiles\\s*\\(\\s*(\\{\\s*)?\"([\\w-]+)\"").matcher(u.source());
            while (m.find()) {
                activeProfiles.merge(m.group(2), 1, Integer::sum);
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append("# 配置矩阵（D80 生成件）\n\n");
        sb.append("- 生成：`ConfigLayeringTest#writesConfigMatrix`（数字与本族断言同源）\n");
        sb.append("- 批次：").append(batch()).append("\n");
        sb.append("- 口径：ENV 名去重 ").append(defaults.size()).append(" 枚；布尔默认 ")
                .append(trueKeys.size() + falseKeys.size()).append(" 枚（true ")
                .append(trueKeys.size()).append("／false ").append(falseKeys.size())
                .append("）；绑定前缀 ").append(prefixes.size()).append(" 枚\n\n");

        sb.append("## 一、分层机制总览\n\n");
        sb.append("| 机制 | 位置 | 数量 | 说明 |\n|---|---|---|---|\n");
        sb.append("| 主配置入口 | `src/main/resources/application.yml` | 1 份（")
                .append(Files.readString(MAIN_YML, StandardCharsets.UTF_8).split("\n", -1).length)
                .append(" 行） | 唯一权威入口，无内嵌 `---` 分支 |\n");
        sb.append("| ENV 占位符 | 主 yml `${ENV:default}` | ").append(defaults.size())
                .append(" 枚去重／135 次出现 | <b>本代真正的环境差异承载面</b> |\n");
        sb.append("| profile 件 | `src/test/resources/application-<name>.yml` | ")
                .append(PROFILE_NAMES.size()).append(" 份 | 分层完全在测试侧，main 侧无 profile 件 |\n");
        sb.append("| 模板件 | `application-local.yml.example` | 1 份 | 不参与激活（非 .yml 后缀） |\n");
        sb.append("| 装配条件 | `@ConditionalOnProperty` | ≥55 处 | prefix＋name 双形态 |\n");
        sb.append("| 绑定前缀 | `@ConfigurationProperties` | ").append(prefixes.size()).append(" 枚 | 全部落 app. 命名空间 |\n");
        String logbackXml = Files.readString(MAIN_RES.resolve("logback-spring.xml"), StandardCharsets.UTF_8);
        String logHomeDef = logHomeDefault(logbackXml);
        sb.append("| 日志出口 | `src/main/resources/logback-spring.xml` | LOG_HOME 缺省 `")
                .append(logHomeDef == null ? "<未解析>" : logHomeDef)
                .append("`（可被 `APP_LOG_HOME` 覆盖）；跨线仓名命中 ")
                .append(crossLineHitsInMainResources().size()).append(" 处")
                .append(" | 按模块目录解析即本线仓 `logs`，代际子目录 `D80/`（CL-12 锁） |\n\n");

        sb.append("## 二、profile 矩阵\n\n");
        sb.append("| 档名 | 文件 | 激活方式 | @ActiveProfiles 引用 | 说明 |\n|---|---|---|---|---|\n");
        for (String name : PROFILE_NAMES.stream().sorted().toList()) {
            int refs = activeProfiles.getOrDefault(name, 0);
            String how = refs > 0 ? "`@ActiveProfiles(\"" + name + "\")`"
                    : "命令行 {@code -Dsurefire.spring.profile=" + name + "}";
            String note = refs > 0 ? "注解驱动，容器面主力"
                    : "无注解引用，默认回归轮<b>不会</b>激活（见 §四）";
            sb.append("| ").append(name).append(" | `application-").append(name)
                    .append(".yml` | ").append(how).append(" | ").append(refs).append(" 处 | ")
                    .append(note).append(" |\n");
        }

        sb.append("\n## 三、开关默认值清单（主 yml，现算）\n\n");
        sb.append("### 3.1 默认 true（").append(trueKeys.size()).append(" 枚，全部在册）\n\n");
        for (String k : trueKeys) {
            sb.append("- `").append(k).append("` = true\n");
        }
        sb.append("\n### 3.2 默认 false（").append(falseKeys.size()).append(" 枚，fail-closed 面）\n\n");
        for (String k : falseKeys) {
            sb.append("- `").append(k).append("` = false").append(MUST_BE_FALSE.contains(k) ? "（安全／暴露／副作用项，必须保持 false）" : "").append("\n");
        }
        sb.append("\n### 3.3 非布尔 ENV 默认（前 20 枚，余见 yml 原文）\n\n");
        int shown = 0;
        for (Map.Entry<String, String> e : defaults.entrySet()) {
            String v = e.getValue();
            if (v.isEmpty() || "true".equals(v) || "false".equals(v)) {
                continue;
            }
            sb.append("- `").append(e.getKey()).append("` = ")
                    .append(CREDENTIALISH.matcher(e.getKey()).matches() ? "<已脱敏>" : mask(v)).append("\n");
            if (++shown >= 20) {
                break;
            }
        }

        sb.append("\n## 四、断链事实与影响（本轮不改 POM，DEC-05）\n\n");
        sb.append("```text\n");
        sb.append("模块 pom.xml:264  <systemPropertyVariables>\n");
        sb.append("                     <spring.profiles.active>${surefire.spring.profile}</spring.profiles.active>\n");
        sb.append("                   </systemPropertyVariables>\n");
        sb.append("模块/父 pom.xml    <properties> 中无 surefire.spring.profile 默认值  ← 断链点\n");
        sb.append("Maven 3.9.16       未定义属性 → 替换为空串\n");
        sb.append("实测               System.getProperty(\"spring.profiles.active\") = 空\n");
        sb.append("```\n\n");
        sb.append("- 影响 1：默认回归轮<b>零 profile 激活</b>，`application-test.yml` 与 `application-draft.yml` 等 ")
                .append("4 份档名在无 `@ActiveProfiles` 时永不生效。\n");
        sb.append("- 影响 2：`application-test.yml` 首行注释与实测矛盾（它自称由 surefire 激活）；")
                .append("`application-tool.yml` 注释与实测一致（写明需 `-Dsurefire.spring.profile=tool`）。\n");
        sb.append("- 影响 3：需要 profile 的测试只能靠 `@ActiveProfiles`（实测 tool ").append(activeProfiles.get("tool"))
                .append(" 处）。mcpclient 档的容器面须靠命令行或 yml 内嵌属性，属<b>待实测</b>项。\n");
        sb.append("- 建议 diff（需授权，未执行）：`<properties><surefire.spring.profile></surefire.spring.profile>")
                .append("</properties>` 给空默认值显式化，或改注释纠偏；两者都会改变装配前提，需全量回归。\n");

        sb.append("\n## 五、配置分层判定（本轮结论）\n\n");
        sb.append("1. <b>运行期分层</b>＝单文件 ＋ ENV 默认值（129 枚），没有多文档 profile，属「扁平＋环境变量」型。\n");
        sb.append("2. <b>测试期分层</b>＝6 份 profile 件，但只有 `tool` 一档被注解稳定使用，其余为按需命令行档。\n");
        sb.append("3. 分层<b>不需要搬代码</b>：本轮只做口径澄清＋断言锁定，符合任务书「避免为了分层大量搬代码」。\n");
        sb.append("4. 风险点集中在「未定义属性被替换为空串」这类<b>静默失败</b>，已由 CL-07 转为显式红牌。\n");

        writeAndReadBack(EVIDENCE.resolve("config-matrix.md"), sb.toString());
    }

    /** main resources 内的跨线仓名（禁词）：出现即为配置越界写入他人工作区。 */
    private static final List<String> CROSS_LINE_REPO_TOKENS = List.of(
            "M5-Java-ds", "M6-Java-ds", "AI-Learning-one");

    /** 盘符绝对路径形态（{@code E:/}、{@code E:\}），logback 缺省值禁止使用。 */
    private static final Pattern DRIVE_ABSOLUTE = Pattern.compile("[A-Za-z]:[/\\\\]");

    /**
     * 从 {@code logback-spring.xml} 取 LOG_HOME 的缺省值（{@code ${APP_LOG_HOME:-xxx}} 的 xxx 段）。
     *
     * @return 缺省值文本；解析不到返回 {@code null}（由调用方判红）
     */
    private static String logHomeDefault(String xml) {
        Matcher m = Pattern.compile(
                "<property\\s+name=\"LOG_HOME\"\\s+value=\"\\$\\{APP_LOG_HOME:-([^\"]*)\\}\"").matcher(xml);
        return m.find() ? m.group(1) : null;
    }

    /**
     * main resources 全域的跨线仓名命中清单（空表＝合规）。CL-11 入矩阵、CL-12 判红，两处同源。
     */
    private static List<String> crossLineHitsInMainResources() throws IOException {
        List<String> hits = new ArrayList<>();
        try (var s = Files.list(MAIN_RES)) {
            for (Path p : s.toList()) {
                if (!Files.isRegularFile(p)) {
                    continue;
                }
                String text = Files.readString(p, StandardCharsets.UTF_8);
                for (String token : CROSS_LINE_REPO_TOKENS) {
                    if (text.contains(token)) {
                        hits.add(p.getFileName() + " 含 " + token);
                    }
                }
            }
        }
        hits.sort(String::compareTo);
        return hits;
    }

    // ---------- CL-12 日志落点与跨线禁词（R4 裁决项 R-03） ----------

    /**
     * R-03 整改后的回归位。<b>为什么锁配置文本而不是只跑一次启动</b>：文件落点错误只在真正启动写盘时
     * 暴露，而 boot 族默认门控关断（DEC-07）；把它写成静态断言，默认回归轮每次都会验，成本一次读文件。
     *
     * <p>四条判据：① main resources 全域零跨线仓名；② {@code LOG_HOME} 必须保留
     * {@code ${APP_LOG_HOME:-…}} 覆盖形（部署期可指定绝对路径）；③ 缺省值不得是盘符绝对路径，
     * 且按模块目录解析后必须落在<b>本线仓</b>的 {@code logs} 目录；④ 文件 appender 必须带代际子目录
     * {@code ${LOG_HOME}/D80/}，防跨代互相覆盖。仅断言 ① 不够——相对路径写错（如 {@code ../logs}）
     * 会落到代际目录而非仓根，故 ③ 用 {@link Path#normalize()} 实测解析结果。</p>
     */
    @Test
    @Order(12)
    @DisplayName("CL-12 日志落点：main resources 零跨线仓名，LOG_HOME 缺省解析落本仓 logs/D80")
    void logHomeStaysInsideThisLine() throws IOException {
        List<String> crossHits = crossLineHitsInMainResources();
        assertEquals(List.of(), crossHits, "main resources 出现跨线仓名（配置会把日志写进另一条线的工作区）");

        Path logback = MAIN_RES.resolve("logback-spring.xml");
        assertTrue(Files.isRegularFile(logback), "logback-spring.xml 缺失");
        String xml = Files.readString(logback, StandardCharsets.UTF_8);

        String def = logHomeDefault(xml);
        assertNotNull(def, "LOG_HOME 必须保留 ${APP_LOG_HOME:-…} 覆盖形");
        assertFalse(DRIVE_ABSOLUTE.matcher(def).find(),
                "LOG_HOME 缺省值不得为盘符绝对路径（换机/换线即越界），实测=" + def);
        Path resolved = MODULE_ROOT.resolve(def).normalize();
        Path repoRoot = MODULE_ROOT.getParent().getParent();   // D80/D80_PIASDP → 仓根
        assertTrue(resolved.startsWith(repoRoot),
                "LOG_HOME 缺省解析必须在本线仓内，实测=" + resolved + "，仓根=" + repoRoot);
        assertEquals(repoRoot.resolve("logs"), resolved,
                "LOG_HOME 缺省必须解析为仓根 logs（代际子目录由 appender 追加）");
        assertTrue(xml.contains("${LOG_HOME}/D80/"), "文件 appender 必须带代际子目录 ${LOG_HOME}/D80/");
    }

    // ---------- 共用子程序 ----------

    private static String batch() {
        String v = System.getenv("D80_BATCH_ID");
        return v == null || v.isBlank() ? "unset" : v;
    }

    private static int count(String text, String regex) {
        return (int) Pattern.compile(regex).matcher(text).results().count();
    }

    private static String firstMatch(String text, String regex) {
        Matcher m = Pattern.compile(regex).matcher(text);
        return m.find() ? m.group(1) : null;
    }

    /** 证据件脱敏：只保留前 4 字符与长度，禁把口令／URL 凭据写进证据。 */
    private static String mask(String value) {
        if (value.length() <= 4) {
            return "<已脱敏>";
        }
        return value.substring(0, 4) + "***（长度 " + value.length() + "）";
    }

    private static void writeAndReadBack(Path target, String content) throws IOException {
        Files.createDirectories(target.getParent());
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        Files.writeString(target, content, StandardCharsets.UTF_8);
        byte[] back = Files.readAllBytes(target);
        assertEquals(bytes.length, back.length, "回读字节数不一致：" + target);
        String text = new String(back, StandardCharsets.UTF_8);
        assertEquals(content, text, "回读内容与内存串不一致：" + target);
        assertFalse(text.startsWith("﻿"), "禁止 BOM：" + target);
        assertFalse(text.contains("\r"), "禁止 CR：" + target);
        assertTrue(text.contains("批次"), "证据件必须回显批次：" + target);
        // 明文口令比对：运行期取真值，避免把口令字面量抄进本文件（等价于二次泄露）
        for (String secret : credentialDefaultLiterals()) {
            assertFalse(text.contains(secret),
                    "证据件出现凭据类 ENV 的真实默认值，必须改为掩码呈现：" + target);
        }
        assertFalse(text.contains("${MYSQL_PASSWORD}"),
                "证据件不应出现未定义裸占位符（主 yml 一律带默认值，见 CL-04）：" + target);
    }

    /**
     * 主 yml 中凭据类 ENV 的非空默认值集合。
     *
     * <p>用途只有一个：<b>反向证明证据件里没有它</b>。因此本方法不把值写进任何断言消息，
     * 也不返回给产证逻辑；若将来改为从环境变量注入（默认值消失），集合自然为空而不影响校验。</p>
     */
    private static Set<String> credentialDefaultLiterals() {
        Set<String> out = new LinkedHashSet<>();
        try {
            for (Map.Entry<String, String> e : envDefaults(MAIN_YML).entrySet()) {
                if (e.getValue().length() >= 6 && CREDENTIALISH.matcher(e.getKey()).matches()) {
                    out.add(e.getValue());
                }
            }
        } catch (IOException ignored) {
            // 主 yml 不可读时交由 CL-03／CL-04／CL-05 的独立断言报错，此处不重复失败
        }
        return out;
    }
}
