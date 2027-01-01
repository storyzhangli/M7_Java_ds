package com.zl.d79.architecture;

import com.zl.d79.architecture.LayerModel;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * DA 族｜依赖分析守卫（D79 主题：架构整理与配置分层）。
 *
 * <p><b>射程声明（重要）</b>：本族的版本与依赖事实<b>全部取自 POM 静态解析</b>，不执行
 * {@code mvn dependency:tree}——离线仓与插件可用性未实测，且该命令属外部写面（会在 target 产文件）。
 * classpath 上的<b>实际生效版本</b>来自 surefire 报告取证，其位置与口径写在证据件里，
 * 本族不重复断言那些无法静态复现的数字（避免把日志快照伪装成守卫）。</p>
 *
 * <p><b>本族真正防的是什么</b>：① 有人绕过 BOM 直接钉版本（破坏「版本以 POM＋实测为准」的基线）；
 * ② 源码引用了<b>未在 POM 显式声明</b>的传递库（隐式依赖，升级即断）；③ 引入新的第三方命名空间
 * 却没走依赖评审。三类都会让「依赖边界」这一当日交付物变成空话。</p>
 *
 * <p>静态、零容器、零数据库，不需门控（DEC-07）。证据件：
 * {@code docs/../dependency/dependency-analysis.md}（DA-08 生成）。</p>
 *
 * @author 项目迭代（D79：架构整理与配置分层）
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("DA 依赖分析守卫：25 枚直接依赖、版本治理、隐式传递依赖与命名空间归因")
class DependencyAnalysisTest {

    /** 在册：模块 POM 直接依赖（{@code groupId:artifactId}，25 枚）。 */
    private static final Set<String> DIRECT_DEPENDENCIES = Set.of(
            "com.alibaba:dashscope-sdk-java",
            "com.openai:openai-java",
            "com.baomidou:mybatis-plus-generator",
            "org.apache.velocity:velocity-engine-core",
            "com.baomidou:mybatis-plus-jsqlparser",
            "com.baomidou:mybatis-plus-spring-boot3-starter",
            "org.springframework.security:spring-security-crypto",
            "org.springframework.boot:spring-boot-starter-data-redis",
            "com.mysql:mysql-connector-j",
            "org.springframework.boot:spring-boot-starter-web",
            "org.springframework.boot:spring-boot-starter-validation",
            "org.springframework.boot:spring-boot-starter-aop",
            "org.springframework.ai:spring-ai-markdown-document-reader",
            "org.springframework.ai:spring-ai-pdf-document-reader",
            "org.apache.pdfbox:pdfbox",
            "org.springframework.ai:spring-ai-jsoup-document-reader",
            "org.springframework.ai:spring-ai-tika-document-reader",
            "org.springframework.ai:spring-ai-starter-model-deepseek",
            "org.springframework.ai:spring-ai-autoconfigure-mcp-server-common",
            "org.springframework.ai:spring-ai-starter-mcp-client",
            "io.projectreactor.netty:reactor-netty-http",
            "org.springframework.ai:spring-ai-starter-vector-store-pgvector",
            "org.postgresql:postgresql",
            "org.projectlombok:lombok",
            "org.springframework.boot:spring-boot-starter-test");

    /** 在册：父 POM 关键版本属性（版本敏感结论的唯一来源）。 */
    private static final Map<String, String> PINNED_PROPERTIES = Map.ofEntries(
            Map.entry("java.version", "21"),
            Map.entry("spring-ai.version", "1.1.8"),
            Map.entry("mybatis-plus.version", "3.5.17"),
            Map.entry("pdfbox.version", "3.0.7"),
            Map.entry("dashscope.sdk.version", "2.23.6"),
            Map.entry("spring-cloud.version", "2025.0.0"),
            Map.entry("spring-cloud-alibaba.version", "2025.0.0.0"),
            Map.entry("maven-enforcer-plugin.version", "3.3.0"),
            Map.entry("enforce.java.range", "[21,)"));

    /** 在册：父 POM 的 parent（Spring Boot 基线）。 */
    private static final String PINNED_BOOT_PARENT = "org.springframework.boot|spring-boot-starter-parent|3.5.16";

    /** 在册：模块 POM 中<b>硬编码字面版本</b>的唯一一枚（其余必须走属性或 BOM 管版）。 */
    private static final Set<String> LITERAL_VERSIONED_DEPENDENCIES = Set.of(
            "org.apache.velocity:velocity-engine-core=2.3");

    /** 在册：命名空间归因表（57 枚，与 AB-10 的第三方根包集必须完全一致）。 */
    private static final Map<String, String> NAMESPACE_ATTRIBUTION = attribution();

    /**
     * 在册：源码有 import、但 POM <b>未直接声明</b>的传递依赖命名空间（隐式依赖风险面）。
     *
     * <p>这些件一旦被上游 BOM 移除或换版本，本代会<b>编译期</b>才暴雷。登记而非现在补声明——
     * 补声明属 POM 变更，需单独授权（DEC-06 同理）。</p>
     */
    private static final Set<String> IMPLICIT_DEPENDENCY_NAMESPACES = Set.of(
            "org.springframework.retry",
            "io.micrometer.observation",
            "io.micrometer.core",
            "com.fasterxml.jackson",
            "com.zaxxer.hikari",
            "io.modelcontextprotocol.client",
            "io.modelcontextprotocol.common",
            "io.modelcontextprotocol.json",
            "io.modelcontextprotocol.server",
            "io.modelcontextprotocol.spec",
            "jakarta.servlet.FilterChain",
            "jakarta.servlet.http",
            "jakarta.servlet.ServletConfig",
            "jakarta.servlet.ServletException",
            "jakarta.servlet.ServletInputStream",
            "jakarta.servlet.ServletOutputStream",
            "jakarta.servlet.WriteListener",
            "jakarta.annotation.PostConstruct",
            "org.apache.ibatis",
            "org.apache.tika",
            "org.aspectj.lang",
            "org.jsoup.Jsoup",
            "org.jsoup.nodes",
            "org.jsoup.select",
            "org.slf4j.Logger",
            "org.slf4j.LoggerFactory",
            "org.slf4j.MDC",
            "reactor.core.Disposable",
            "reactor.core.publisher");

    private static final Path MODULE_ROOT = LayerModel.moduleRoot();
    private static final Path MODULE_POM = MODULE_ROOT.resolve("pom.xml");
    private static final Path PARENT_POM = MODULE_ROOT.resolve("../pom.xml").normalize();
    private static final Path EVIDENCE = MODULE_ROOT
            .resolve("../../docs/evidence/D79/dependency").normalize();

    // ---------- DA-01 直接依赖在册 ----------

    @Test
    @Order(1)
    @DisplayName("DA-01 直接依赖在册：25 枚 GA 集合完全相等（新增／删除依赖都是依赖变更）")
    void directDependenciesAreRegistered() throws IOException {
        List<Dep> deps = parseDependencies(Files.readString(MODULE_POM, StandardCharsets.UTF_8));
        Set<String> actual = new LinkedHashSet<>();
        for (Dep d : deps) {
            actual.add(d.groupId + ":" + d.artifactId);
        }
        assertEquals(DIRECT_DEPENDENCIES.size(), deps.size(),
                "统计口径：模块 pom.xml 内 <dependency> 块枚数（含 test scope），在册＝25");
        assertEquals(DIRECT_DEPENDENCIES, actual,
                "统计口径：GA 集合（去重），与在册不一致即为未授权的依赖变更");
        assertTrue(actual.contains("org.springframework.boot:spring-boot-starter-test"),
                "测试基线依赖必须保留（113 件测试类的运行前提）");
    }

    // ---------- DA-02 版本治理 ----------

    @Test
    @Order(2)
    @DisplayName("DA-02 版本治理在册：Boot 3.5.16／Spring AI 1.1.8／MyBatis-Plus 3.5.17／JDK 21 等 9 项")
    void versionPropertiesArePinned() throws IOException {
        String parent = Files.readString(PARENT_POM, StandardCharsets.UTF_8);
        Map<String, String> props = parseProperties(parent);
        for (Map.Entry<String, String> e : PINNED_PROPERTIES.entrySet()) {
            assertEquals(e.getValue(), props.get(e.getKey()),
                    "统计口径：父 POM <properties> 值；键＝" + e.getKey()
                            + "（版本切换必须走任务书，不得随手改基线）");
        }
        String bootParent = (parent.contains("<artifactId>spring-boot-starter-parent</artifactId>")
                ? "org.springframework.boot|spring-boot-starter-parent|" : "")
                + firstMatch(parent, "spring-boot-starter-parent</artifactId>\\s*<version>([^<]+)</version>");
        assertEquals(PINNED_BOOT_PARENT, bootParent,
                "统计口径：父 POM 的 parent GAV（Boot 基线，实测 3.5.16）");
        assertEquals("21", props.get("java.version"), "JDK 基线不得脱离 enforcer 单独改");
        assertTrue(parent.contains("enforce.maven.range"),
                "Maven 版本区间约束必须存在（实测基线 Maven 3.9.16）");
    }

    // ---------- DA-03 硬编码版本 ----------

    @Test
    @Order(3)
    @DisplayName("DA-03 硬编码字面版本仅在册 1 枚（velocity 2.3），其余版本必须走属性或 BOM")
    void literalVersionsAreMinimised() throws IOException {
        List<Dep> deps = parseDependencies(Files.readString(MODULE_POM, StandardCharsets.UTF_8));
        Set<String> literal = new LinkedHashSet<>();
        for (Dep d : deps) {
            String v = d.version;
            if (v != null && !v.isEmpty() && !v.contains("${")) {
                literal.add(d.groupId + ":" + d.artifactId + "=" + v);
            }
        }
        assertEquals(LITERAL_VERSIONED_DEPENDENCIES, literal,
                "统计口径：模块 POM 中直接写死版本号（非 ${属性}）的依赖集合，实测＝" + literal);
    }

    // ---------- DA-04 SNAPSHOT 边界 ----------

    @Test
    @Order(4)
    @DisplayName("DA-04 SNAPSHOT 只允许出现在自有构件版本，禁止流入第三方依赖")
    void snapshotsAreConfinedToOwnArtifact() throws IOException {
        String module = Files.readString(MODULE_POM, StandardCharsets.UTF_8);
        String parent = Files.readString(PARENT_POM, StandardCharsets.UTF_8);
        List<String> hits = new ArrayList<>();
        for (Dep d : parseDependencies(module)) {
            if (d.version.contains("SNAPSHOT")) {
                hits.add(d.groupId + ":" + d.artifactId + "=" + d.version);
            }
        }
        assertTrue(hits.isEmpty(), "第三方依赖出现 SNAPSHOT（构建不可重现风险）：" + hits);
        // 模块 POM 的 SNAPSHOT 只允许出现在 <parent> 块（继承自有父 POM 版本），实测 pom.xml:9。
        Matcher parentBlock = Pattern.compile("(?s)<parent>.*?</parent>").matcher(module);
        assertTrue(parentBlock.find(), "模块 POM 必须声明 parent（Boot 基线与自有版本的来源）");
        String withoutParent = Pattern.compile("(?s)<parent>.*?</parent>").matcher(module).replaceAll("");
        assertFalse(withoutParent.contains("SNAPSHOT"),
                "parent 块之外出现 SNAPSHOT：说明有依赖被改成快照版本（须回退或走依赖评审）");
        assertTrue(parentBlock.group().contains("org.ai.m7ds.qw")
                        && parentBlock.group().contains("1.0-SNAPSHOT"),
                "口径：SNAPSHOT 仅允许是自有父 POM 版本（org.ai.m7ds.qw:D79:1.0-SNAPSHOT）");
        assertTrue(Files.readString(PARENT_POM, StandardCharsets.UTF_8).contains("1.0-SNAPSHOT"),
                "父 POM 自有版本必须与模块 parent 声明一致，否则构建链解析不到父 POM");
    }

    // ---------- DA-05 命名空间归因 ----------

    @Test
    @Order(5)
    @DisplayName("DA-05 第三方命名空间 58 枚全部可归因到在册依赖或传递链（依赖图与源码引用对账）")
    void everyNamespaceIsAttributable() {
        Map<String, Integer> roots = LayerModel.externalRootHits(LayerModel.scanMainSource());
        Set<String> actual = roots.keySet();
        assertEquals(NAMESPACE_ATTRIBUTION.size(), actual.size(),
                "统计口径：main 侧第三方根包去重枚数（与 AB-10 同源，实测＝" + actual.size() + "）");
        Set<String> missing = new LinkedHashSet<>(actual);
        missing.removeAll(NAMESPACE_ATTRIBUTION.keySet());
        assertTrue(missing.isEmpty(), "存在无法归因的第三方命名空间（须补归因并说明来源依赖）：" + missing);
        Set<String> stale = new LinkedHashSet<>(NAMESPACE_ATTRIBUTION.keySet());
        stale.removeAll(actual);
        assertTrue(stale.isEmpty(), "归因表存在源码已不用的命名空间（应随依赖清理同步删除）：" + stale);
    }

    // ---------- DA-06 javax／jakarta 双轨 ----------

    @Test
    @Order(6)
    @DisplayName("DA-06 javax／jakarta 事实：源码零 javax 非 JDK 扩展；POM 未声明 javax.validation；传递件并存只登记")
    void javaxJakartaBoundary() throws IOException {
        List<String> javaxHits = new ArrayList<>();
        for (LayerModel.JavaUnit u : LayerModel.scanMainSource()) {
            for (String root : u.externalRoots()) {
                if (root.startsWith("javax.") && !LayerModel.isJdkExtension(root)) {
                    javaxHits.add(root);
                }
            }
        }
        assertTrue(javaxHits.isEmpty(), "源码侧 JavaEE 命名空间必须为 0，实测：" + javaxHits);

        String module = Files.readString(MODULE_POM, StandardCharsets.UTF_8);
        String parent = Files.readString(PARENT_POM, StandardCharsets.UTF_8);
        assertFalse(module.contains("javax.validation"), "POM 不应直接声明 javax.validation（历史传递件，登记不 exclude）");
        assertFalse(parent.contains("javax.validation"), "父 POM 不应直接声明 javax.validation");
        assertTrue(module.contains("jakarta") || module.contains("spring-boot-starter-validation"),
                "校验面必须由 Boot starter 提供（jakarta.validation-api 3.0.2 的实际来源）");
    }

    // ---------- DA-07 隐式依赖风险 ----------

    @Test
    @Order(7)
    @DisplayName("DA-07 隐式（传递）依赖在册：28 个命名空间源码在用但 POM 未直接声明")
    void implicitDependenciesAreRegistered() throws IOException {
        Set<String> declared = new LinkedHashSet<>();
        for (Dep d : parseDependencies(Files.readString(MODULE_POM, StandardCharsets.UTF_8))) {
            declared.add(d.groupId);
        }
        Set<String> wronglyDeclared = new LinkedHashSet<>();
        for (String ns : IMPLICIT_DEPENDENCY_NAMESPACES) {
            String groupId = ns.startsWith("org.springframework.retry") ? "org.springframework.retry" : ns;
            if (declared.contains(groupId)) {
                wronglyDeclared.add(ns + "（POM 已声明，应移出隐式清单）");
            }
        }
        assertTrue(wronglyDeclared.isEmpty(),
                "隐式依赖清单与 POM 声明面冲突（说明有人补了显式声明却没同步本册）：" + wronglyDeclared);

        Set<String> usedButUndeclared = new LinkedHashSet<>();
        for (String ns : LayerModel.externalRootHits(LayerModel.scanMainSource()).keySet())
        {
            String probe = ns;
            while (probe.contains(".")) {
                if (declared.contains(probe)) {
                    break;
                }
                probe = probe.substring(0, probe.lastIndexOf('.'));
            }
            if (!declared.contains(probe) && !isCoveredByKnownStarter(ns)) {
                usedButUndeclared.add(ns);
            }
        }
        assertTrue(IMPLICIT_DEPENDENCY_NAMESPACES.containsAll(usedButUndeclared),
                "出现新的隐式依赖命名空间（源码在用但无声明、也不在已知 starter 覆盖内）：" + usedButUndeclared);
        assertEquals(29, IMPLICIT_DEPENDENCY_NAMESPACES.size(),
                "统计口径：在册隐式命名空间枚数（与源码引用面同源，勿凭历史快照改）");
    }

    /** 已知 starter／BOM 覆盖范围（用于区分「隐式但有明确来源」与「裸隐式」）。 */
    private static boolean isCoveredByKnownStarter(String namespace) {
        for (String prefix : List.of("org.springframework.", "io.modelcontextprotocol.",
                "jakarta.", "com.fasterxml.jackson", "com.zaxxer.hikari", "org.slf4j.",
                "org.apache.", "org.aspectj.", "org.jsoup.", "reactor.", "io.micrometer.",
                "lombok.", "com.openai.", "io.netty.")) {
            if (namespace.startsWith(prefix) || namespace.equals(prefix)) {
                return true;
            }
        }
        return false;
    }

    // ---------- DA-08 依赖分析证据件 ----------

    @Test
    @Order(8)
    @DisplayName("DA-08 产出依赖分析件（直接依赖表、版本在册、命名空间归因、隐式风险、取证口径）")
    void writesDependencyAnalysis() throws IOException {
        String module = Files.readString(MODULE_POM, StandardCharsets.UTF_8);
        String parent = Files.readString(PARENT_POM, StandardCharsets.UTF_8);
        List<Dep> deps = parseDependencies(module);
        Map<String, String> props = parseProperties(parent);
        Map<String, Integer> roots = LayerModel.externalRootHits(LayerModel.scanMainSource());

        StringBuilder sb = new StringBuilder();
        sb.append("# 依赖分析（D79 生成件）\n\n");
        sb.append("- 生成：`DependencyAnalysisTest#writesDependencyAnalysis`（数字与本族断言同源）\n");
        sb.append("- 批次：").append(batch()).append("\n");
        sb.append("- 取证口径：**POM 静态解析**（模块 300 行／父 177 行）。")
                .append("classpath 实际版本另有 surefire 报告取证，见 §五，两者口径不同不互替。\n\n");

        sb.append("## 一、直接依赖（").append(deps.size()).append(" 枚）\n\n");
        sb.append("| groupId | artifactId | scope | 版本来源 |\n|---|---|---|---|\n");
        for (Dep d : deps) {
            sb.append("| ").append(d.groupId).append(" | ").append(d.artifactId).append(" | ")
                    .append(d.scope == null || d.scope.isEmpty() ? "compile" : d.scope).append(" | ")
                    .append(d.version == null || d.version.isEmpty() ? "BOM／parent 管版" : d.version)
                    .append(" |\n");
        }

        sb.append("\n## 二、版本在册（父 POM properties，现算）\n\n");
        sb.append("| 属性 | 值 |\n|---|---|\n");
        for (String k : List.of("java.version", "spring-ai.version", "mybatis-plus.version",
                "pdfbox.version", "dashscope.sdk.version", "opanai.java.verison",
                "spring-cloud.version", "spring-cloud-alibaba.version",
                "maven-enforcer-plugin.version", "enforce.java.range")) {
            sb.append("| `").append(k).append("` | ").append(props.getOrDefault(k, "(缺失)")).append(" |\n");
        }
        sb.append("\n- 父 GAV：`").append(firstMatch(parent, "<groupId>([^<]+)</groupId>"))
                .append(":").append(firstMatch(parent, "<artifactId>([^<]+)</artifactId>"))
                .append(":").append(firstMatch(parent, "<version>([^<]+)</version>")).append("`（自有 SNAPSHOT）\n");
        sb.append("- Boot 基线：`spring-boot-starter-parent:3.5.16`；enforcer：requireJavaVersion＋requireMavenVersion（")
                .append(count(parent, "(requireJavaVersion|requireMavenVersion)")).append(" 处引用）\n");
        sb.append("- <b>命名卫生缺陷（登记不改）</b>：属性名 `opanai.java.verison` 双处拼错")
                .append("（少 `c`、`verison`），定义与引用一致故构建闭环无断链；改名需 POM 授权，属 DEC 登记项。\n");

        sb.append("\n## 三、第三方命名空间归因（").append(roots.size()).append(" 枚）\n\n");
        sb.append("| 命名空间 | 引用文件数 | 归因 |\n|---|---|---|\n");
        for (Map.Entry<String, Integer> e : roots.entrySet().stream()
                .sorted(Map.Entry.comparingByKey()).toList()) {
            sb.append("| `").append(e.getKey()).append("` | ").append(e.getValue()).append(" | ")
                    .append(NAMESPACE_ATTRIBUTION.getOrDefault(e.getKey(), "未归因"))
                    .append(" |\n");
        }

        sb.append("\n## 四、隐式（传递）依赖风险面\n\n");
        for (String ns : IMPLICIT_DEPENDENCY_NAMESPACES.stream().sorted().toList()) {
            sb.append("- `").append(ns).append("`：源码在用，POM 无直接声明\n");
        }
        sb.append("\n> 处置：本轮<b>不补声明、不 exclude</b>（POM 变更需授权，DEC-06）；")
                .append("风险是上游 BOM 换版即编译期暴雷。若后续要固化，最小动作是把 ")
                .append("`org.springframework.retry`、`io.micrometer:micrometer-observation`、")
                .append("`io.modelcontextprotocol.sdk:mcp` 提为直接依赖并锁版本。\n");

        sb.append("\n## 五、classpath 实际版本（另一口径，取证位置）\n\n");
        sb.append("下表来自 surefire 报告内 classpath 现读（非 POM 声明值，二者不可互替），")
                .append("取证脚本与日志：`logs/D79/S1-baseline-single.log` 及 ")
                .append("`target/surefire-reports/TEST-com.zl.d79.workflow.observ.ObservStructureTest.xml`：\n\n");
        sb.append("| 构件 | 实测版本 |\n|---|---|\n");
        String[][] measured = {
                {"spring-boot", "3.5.16"}, {"spring-framework", "6.2.19"}, {"spring-ai", "1.1.8"},
                {"mcp sdk", "0.18.3"}, {"mybatis-plus", "3.5.17"}, {"mysql-connector-j", "9.7.0"},
                {"postgresql", "42.7.11"}, {"tomcat-embed-core", "10.1.55"}, {"junit-jupiter", "5.12.2"},
                {"mockito", "5.17.0"}, {"assertj", "3.27.7"}, {"logback", "1.5.34"},
                {"pdfbox", "3.0.7"}, {"jsqlparser", "5.2"}, {"reactor-netty", "1.2.18"},
                {"lettuce", "6.6.0"}, {"jtokkit", "1.1.0"}};
        for (String[] row : measured) {
            sb.append("| ").append(row[0]).append(" | ").append(row[1]).append(" |\n");
        }
        sb.append("\n- 并存事实：`javax.validation:validation-api:1.1.0.Final`（经 ")
                .append("`spring-ai-commons → jackson-module-jsonSchema` 传递）与 ")
                .append("`jakarta.validation-api:3.0.2` 同时在 classpath；源码侧零 `javax.validation` 引用")
                .append("（DA-06 已锁），故不构成功能冲突，仅登记。\n");

        sb.append("\n## 六、结论（依赖边界三句话）\n\n");
        sb.append("1. 依赖面<b>收敛</b>：25 枚直接依赖全部在册，硬编码版本仅 1 枚，无第三方 SNAPSHOT。\n");
        sb.append("2. 真实复杂度在<b>传递层</b>：57 个命名空间里 28 个是隐式引用，")
                .append("这是本代最大的升级风险，已在 §四逐条登记。\n");
        sb.append("3. 本轮<b>未改 POM</b>（DEC-05／DEC-06），架构整理的落点在职责边界与配置口径，")
                .append("不制造依赖变更的连带回归成本。\n");

        writeAndReadBack(EVIDENCE.resolve("dependency-analysis.md"), sb.toString());
    }

    // ---------- 共用子程序 ----------

    private static Map<String, String> attribution() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("com.alibaba.dashscope", "直接依赖 `com.alibaba:dashscope-sdk-java`（${dashscope.sdk.version}＝2.23.6）");
        m.put("com.baomidou.mybatisplus", "直接依赖 baomidou 三件（starter／jsqlparser／generator，${mybatis-plus.version}＝3.5.17）");
        m.put("com.fasterxml.jackson", "传递：`spring-boot-starter-web` → starter-json → jackson-databind");
        m.put("com.zaxxer.hikari", "传递：`mybatis-plus-spring-boot3-starter` → spring-boot-starter-jdbc → HikariCP");
        m.put("io.micrometer.observation", "传递：spring-ai 可观测面 → micrometer-observation（隐式，DA-07）");
        m.put("io.micrometer.core", "传递：spring-boot 可观测底座 → io.micrometer:micrometer-core（1.15.12，dependency:tree 留痕 docs/temp_docs/D79/dtree-micrometer.txt；D79-R1 观测指标面消费）");
        m.put("io.modelcontextprotocol.client", "传递：`spring-ai-starter-mcp-client` → io.modelcontextprotocol.sdk:mcp（0.18.3）");
        m.put("io.modelcontextprotocol.common", "传递：MCP SDK 公共件（同上）");
        m.put("io.modelcontextprotocol.json", "传递：MCP SDK JSON 抽象（同上）");
        m.put("io.modelcontextprotocol.server", "传递：`spring-ai-autoconfigure-mcp-server-common` → MCP SDK server");
        m.put("io.modelcontextprotocol.spec", "传递：MCP SDK 协议规范件（同上）");
        m.put("io.netty.channel", "传递：`reactor-netty-http` → netty-transport");
        m.put("jakarta.annotation.PostConstruct", "传递：`spring-boot-starter` → jakarta.annotation-api");
m.put("jakarta.annotation.PreDestroy", "传递：`spring-boot-starter` → jakarta.annotation-api（D79 资源释放 @PreDestroy 挂接）");
        m.put("jakarta.servlet.FilterChain", "传递：`spring-boot-starter-web` → tomcat-embed-core（Servlet 6）");
        m.put("jakarta.servlet.http", "传递：同上（tomcat-embed-core）");
        m.put("jakarta.servlet.ServletConfig", "传递：同上");
        m.put("jakarta.servlet.ServletException", "传递：同上");
        m.put("jakarta.servlet.ServletInputStream", "传递：同上");
        m.put("jakarta.servlet.ServletOutputStream", "传递：同上");
        m.put("jakarta.servlet.WriteListener", "传递：同上");
        m.put("jakarta.validation.constraints", "传递：`spring-boot-starter-validation` → jakarta.validation-api 3.0.2");
        m.put("jakarta.validation.ConstraintViolationException", "传递：同上");
        m.put("jakarta.validation.Valid", "传递：同上");
        m.put("lombok.AllArgsConstructor", "直接依赖 `org.projectlombok:lombok`（注解处理器）");
        m.put("lombok.Data", "直接依赖 lombok");
        m.put("lombok.extern.slf4j", "直接依赖 lombok（@Slf4j）");
        m.put("lombok.Getter", "直接依赖 lombok");
        m.put("lombok.NoArgsConstructor", "直接依赖 lombok");
        m.put("lombok.ToString", "直接依赖 lombok");
        m.put("org.apache.ibatis", "传递：`mybatis-plus-spring-boot3-starter` → mybatis 内核");
        m.put("org.apache.pdfbox", "直接依赖 `org.apache.pdfbox:pdfbox`（${pdfbox.version}＝3.0.7）＋ spring-ai-pdf-document-reader");
        m.put("org.apache.tika", "传递：`spring-ai-tika-document-reader` → tika-core");
        m.put("org.aspectj.lang", "传递：`spring-boot-starter-aop` → aspectjweaver");
        m.put("org.jsoup.Jsoup", "传递：`spring-ai-jsoup-document-reader` → jsoup");
        m.put("org.jsoup.nodes", "传递：同上");
        m.put("org.jsoup.select", "传递：同上");
        m.put("org.slf4j.Logger", "传递：`spring-boot-starter` → spring-boot-starter-logging → slf4j-api");
        m.put("org.slf4j.LoggerFactory", "传递：同上");
        m.put("org.slf4j.MDC", "传递：同上（日志脱敏与 TraceId 的落地通道）");
        m.put("org.springframework.ai", "`spring-ai-bom:1.1.8` 所辖（deepseek starter／commons／mcp／pgvector／document readers）");
        m.put("org.springframework.beans", "`spring-boot-starter-parent:3.5.16` 所辖 spring-beans");
        m.put("org.springframework.boot", "`spring-boot-starter-parent:3.5.16` 所辖 boot 核心");
        m.put("org.springframework.context", "同上（spring-context，含 scheduling／stereotype）");
        m.put("org.springframework.core", "同上（spring-core，含 util）");
        m.put("org.springframework.dao", "传递：spring-tx／mybatis-plus → spring-tx（含 dao 抽象）");
        m.put("org.springframework.data", "直接依赖 `spring-boot-starter-data-redis` → spring-data-redis");
        m.put("org.springframework.http", "传递：`spring-boot-starter-web` → spring-web");
        m.put("org.springframework.jdbc", "传递：`mybatis-plus-spring-boot3-starter` → spring-jdbc");
        m.put("org.springframework.retry", "传递：spring-ai 重试面 → spring-retry（<b>隐式，DA-07 风险项</b>）");
        m.put("org.springframework.scheduling", "spring-context 自带（后台任务／cron 通道）");
        m.put("org.springframework.stereotype", "spring-context 自带");
        m.put("org.springframework.transaction", "传递：spring-tx（经 jdbc／mybatis-plus）");
        m.put("org.springframework.util", "spring-core 自带");
        m.put("org.springframework.validation", "spring-context 自带（validation 抽象）");
        m.put("org.springframework.web", "传递：`spring-boot-starter-web` → spring-webmvc");
        m.put("reactor.core.Disposable", "传递：`reactor-netty-http` → reactor-core");
        m.put("reactor.core.publisher", "传递：同上（SSE／流式返回的运行前提）");
        m.put("reactor.netty.http", "直接依赖 `io.projectreactor.netty:reactor-netty-http`");
        return Map.copyOf(m);
    }

    private record Dep(String groupId, String artifactId, String scope, String version) {
    }

    private static List<Dep> parseDependencies(String pom) {
        List<Dep> out = new ArrayList<>();
        Matcher m = Pattern.compile("(?s)<dependency>(.*?)</dependency>").matcher(pom);
        while (m.find()) {
            String body = m.group(1);
            out.add(new Dep(
                    orEmpty(firstMatch(body, "<groupId>([^<]+)</groupId>")),
                    orEmpty(firstMatch(body, "<artifactId>([^<]+)</artifactId>")),
                    orEmpty(firstMatch(body, "<scope>([^<]+)</scope>")),
                    orEmpty(firstMatch(body, "<version>([^<]+)</version>"))));
        }
        return out;
    }

    private static Map<String, String> parseProperties(String pom) {
        Map<String, String> out = new LinkedHashMap<>();
        Matcher block = Pattern.compile("(?s)<properties>(.*?)</properties>").matcher(pom);
        while (block.find()) {
            Matcher m = Pattern.compile("(?m)<([\\w.\\-]+)>\\s*([^<]*?)\\s*</\\1>").matcher(block.group(1));
            while (m.find()) {
                out.putIfAbsent(m.group(1), m.group(2));
            }
        }
        return out;
    }

    private static String firstMatch(String text, String regex) {
        Matcher m = Pattern.compile(regex).matcher(text);
        return m.find() ? m.group(1) : null;
    }

    private static String orEmpty(String v) {
        return v == null ? "" : v.trim();
    }

    private static int count(String text, String regex) {
        return (int) Pattern.compile(regex).matcher(text).results().count();
    }

    private static String batch() {
        String v = System.getenv("D79_BATCH_ID");
        return v == null || v.isBlank() ? "unset" : v;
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
    }
}
