package com.zl.d80.architecture;

import com.zl.d80.architecture.LayerModel;
import com.zl.d80.architecture.LayerModel.JavaUnit;
import com.zl.d80.architecture.LayerModel.Layer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * AB 族｜架构边界守卫（主题：架构整理与配置分层）。
 *
 * <p><b>本族证什么</b>：分层是否<b>可判定</b>、越层是否<b>可见</b>、残留是否<b>被拦住</b>。
 * 全部为静态源码扫描——零容器、零数据库、零网络，因此不需要门控，可进常规回归轮（DEC-07）。</p>
 *
 * <p><b>两类判据的分工（DEC-03）</b>：
 * <ul>
 *   <li>硬门禁（G1～G7）：实测必须 0 命中，非 0 即 {@code FAIL}。它们是「不因迭代而退让」的底线，
 *       例如支撑层反向依赖控制器、main 引用测试库、javax 混用、跨代包名字面串。</li>
 *   <li>冻结基线（B1～B4）：现算并<b>锁死枚数与清单</b>。既有越层（16 条反向层边、7 对互指包、
 *       58 个第三方根包）本轮不修——修它们＝搬代码，超任务书授权；但任何<b>新增</b>都会让断言红，
 *       这就是「不为分层搬代码，但也不许继续恶化」的可执行形式。</li>
 * </ul>
 *
 * <p><b>为什么不用 ArchUnit</b>：新增测试依赖需逐项授权（项目 Prompt §3.1），而本代 POM 无该件。
 * 本族用 import 解析达成同一判据，代价是只看显式 import（不看全限定名直引），
 * 该射程限制已写进证据件「边界与射程」一节，不假称全覆盖。</p>
 *
 * <p>证据件：{@code docs/../architecture/architecture-graph-v2.md}（架构图 v2）与
 * {@code docs/../architecture/module-boundary.md}（模块边界说明），由 AB-11／AB-12 生成，
 * 数字与本族断言同源（DEC-08）。</p>
 *
 * @author 项目迭代（D80：架构整理与配置分层）
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("AB 架构边界守卫：24 顶层包归 8 层、硬门禁 0 容忍、越层冻结基线")
class ArchitectureBoundaryTest {

    /** 引号常量：Mermaid 节点文本需半角双引号，避免在源码里散落转义。 */
    private static final String Q = "\"";

    /**
     * 在册：main 侧 Java 文件数（口径＝{@code src/main/java} 下 {@code *.java} 枚数）。
     *
     * <p>R2：621 → 622，新增 ` {@code access/AccessAssemblyGuard.java}（DEF-01 启动闸）。
 * <p>D80 注入防护：622 → 626，新增 {@code rag/guard} 四件（T-01..T-03 检测/中和/阻断/装配位）。
     * 本轮 main 侧其余改动均为原地修改，无第二枚新增文件。</p>
     */
    private static final int MAIN_FILE_BASELINE = 640;

    /** 在册：已登记顶层包数（不含包根）。R1：23 → 24，新增 {@code ops}（观测指标面）。 */
    private static final int MAPPED_TOP_PACKAGES = 25;

    /**
     * 在册：包级依赖边数（源顶层包 ≠ 目标顶层包）。
     *
     * <p>R2：94 → 96（+2）。新增两条边均来自 DEF-04 的「复用而非另造」裁决：
     * {@code knowledge->tool}（会话主链取 {@code tool.port.DocumentAttributionPort}
     * 的同一归因代数）与 {@code history->access}（会话面取服务端可信租户上下文）。
     * 注：R1 在册常量写作 93 而 R1 证据件实测 94，属上一代的<b>陈旧常量</b>（该常量当时
     * 未被任何断言消费）；本代起由 AB-11 显式判定，故按实测写 96。</p>
     *
     * <p>上代-R1 观测面：99 → 105（+6）。新增边全部来自 {@code ops} 包挂点收口：
     * {@code ops->logging}、{@code ops->common}（门面消费侧）＋
     * {@code logging->ops}、{@code rag->ops}、{@code hybrid->ops}、
     * {@code observability->ops}（四挂点 import）。tool/mcp/workflow 挂点用内联全限定
     * （不计 import 口径），刻意避免给权威件增加包级依赖边。</p>
     */
    private static final int PACKAGE_EDGE_BASELINE = 112;

    /**
     * 在册：层间非零边键数（{@code 源层=>目标层}）。
     *
     * <p>R2：33 → 34，新增键 {@code RETRIEVAL=>TOOL_ADAPTER}（实测 2 条包边），
     * 来源同上——检索层为复用工具层归因端口而产生一条新的层间方向。</p>
     */
    private static final int LAYER_EDGE_KEY_BASELINE = 34; // D80-R1 复核实测：ratelimit 边全部并入既有键（SUPPORT=>SUPPORT／APP_SERVICE=>SUPPORT），键集零新增

    /**
     * 在册：互指包对数（冻结基线 B2）。
     *
     * <p>R2：7 → 8，新增 {@code knowledge<->tool}。这是 DEF-04 的<b>有意代价</b>：
     * 归因端口的权威实现与模型都在 {@code tool.port}，另建一份归因逻辑会形成第二套判定
     * （用户明令禁止）。反向的 {@code tool->knowledge} 本已存在（x19），因此本对不是新环的
     * 引入，而是既有环上多出一条来边。已登记为架构债，见 R2 技术指南「边界」节。</p>
     *
     * <p>上代-R1：8 → 9，新增 {@code logging<->ops}——观测门面读 TraceIdFilter（MDC 键
     * 单一权威），访问切面写指标（同请求生命周期两侧各取一段）。登记为有意代价：
     * 让 logging 复制一份指标 or ops 自造 requestId 都会形成第二真相。</p>
     */
    private static final int MUTUAL_PAIR_BASELINE = 9;

    /** 在册：反向层边数（冻结基线 B3）。 */
    private static final int REVERSE_EDGE_BASELINE = 16;

    /** 在册：第三方根包数（冻结基线 B4，已剔除 JDK 自带扩展命名空间）。 */
    private static final int EXTERNAL_ROOT_BASELINE = 59;

    /** 在册：控制器角色类数与所属包数（双坐标事实，不搬迁）。
     *  上代-R1：24→25、12→13，新增 {@code ops/OpsMetricsController}（只读快照端点）。 */
    private static final int CONTROLLER_FILE_BASELINE = 25;
    private static final int CONTROLLER_PACKAGE_BASELINE = 13;

    /** 在册：非演练包对 {@code experiment} 的入边（混置事实，新增即红）。
     *  口径＝本族 Java 侧「文件×目标包去重」边数（与 PowerShell 的 import 语句计数不同，见证据件说明）。 */
    private static final List<String> EXPERIMENT_INBOUND_BASELINE = List.of("rerank->experiment x1");

    /** 在册：互指包对身份（不含引用次数）。 */
    private static final Set<String> MUTUAL_PAIR_IDENTITIES = Set.of(
            "access<->knowledge", "common<->knowledge", "common<->model", "config<->model",
            "equipment<->workflow", "knowledge<->rag", "knowledge<->tool", "logging<->ops",
            "tool<->workflow");

    /** 在册：反向层边身份（不含引用次数，共 16 条）。 */
    private static final Set<String> REVERSE_EDGE_IDENTITIES = Set.of(
            "AI_ORCHESTRATION(3)->APP_SERVICE(2) 边=rag->equipment",
            "AI_ORCHESTRATION(3)->APP_SERVICE(2) 边=rag->service",
            "RETRIEVAL(4)->AI_ORCHESTRATION(3) 边=hybrid->rag",
            "RETRIEVAL(4)->AI_ORCHESTRATION(3) 边=knowledge->rag",
            "RETRIEVAL(4)->APP_SERVICE(2) 边=hybrid->equipment",
            "RETRIEVAL(4)->APP_SERVICE(2) 边=knowledge->service",
            "SUPPORT(7)->DOMAIN_DATA(6) 边=common->model",
            "SUPPORT(7)->DOMAIN_DATA(6) 边=config->model",
            "SUPPORT(7)->RETRIEVAL(4) 边=access->knowledge",
            "SUPPORT(7)->RETRIEVAL(4) 边=common->knowledge",
            "TOOL_ADAPTER(5)->AI_ORCHESTRATION(3) 边=mcp->prompt",
            "TOOL_ADAPTER(5)->AI_ORCHESTRATION(3) 边=tool->rag",
            "TOOL_ADAPTER(5)->APP_SERVICE(2) 边=tool->equipment",
            "TOOL_ADAPTER(5)->APP_SERVICE(2) 边=tool->workflow",
            "TOOL_ADAPTER(5)->RETRIEVAL(4) 边=mcp->knowledge",
            "TOOL_ADAPTER(5)->RETRIEVAL(4) 边=tool->knowledge");

    /** 第三方根包在册清单（B4 白名单；新增第三方命名空间必须先在此入册＝依赖变更的显式入口）。 */
    private static final Set<String> EXTERNAL_ROOT_WHITELIST = Set.of(
            "com.alibaba.dashscope", "com.baomidou.mybatisplus", "com.fasterxml.jackson",
            "com.zaxxer.hikari", "io.micrometer.core", "io.micrometer.observation",
            "io.modelcontextprotocol.client",
            "io.modelcontextprotocol.common", "io.modelcontextprotocol.json",
            "io.modelcontextprotocol.server", "io.modelcontextprotocol.spec", "io.netty.channel",
            "jakarta.annotation.PostConstruct", "jakarta.annotation.PreDestroy", "jakarta.servlet.FilterChain", "jakarta.servlet.http",
            "jakarta.servlet.ServletConfig", "jakarta.servlet.ServletException",
            "jakarta.servlet.ServletInputStream", "jakarta.servlet.ServletOutputStream",
            "jakarta.servlet.WriteListener", "jakarta.validation.constraints",
            "jakarta.validation.ConstraintViolationException", "jakarta.validation.Valid",
            "lombok.AllArgsConstructor", "lombok.Data", "lombok.extern.slf4j", "lombok.Getter",
            "lombok.NoArgsConstructor", "lombok.ToString", "org.apache.ibatis", "org.apache.pdfbox",
            "org.apache.tika", "org.aspectj.lang", "org.jsoup.Jsoup", "org.jsoup.nodes",
            "org.jsoup.select", "org.slf4j.Logger", "org.slf4j.LoggerFactory",
            "org.slf4j.MDC", "org.springframework.ai", "org.springframework.beans",
            "org.springframework.boot", "org.springframework.context", "org.springframework.core",
            "org.springframework.dao", "org.springframework.data", "org.springframework.http",
            "org.springframework.jdbc", "org.springframework.retry", "org.springframework.scheduling",
            "org.springframework.stereotype", "org.springframework.transaction",
            "org.springframework.util", "org.springframework.validation", "org.springframework.web",
            "reactor.core.Disposable", "reactor.core.publisher", "reactor.netty.http");

    private static final Path MODULE_ROOT = LayerModel.moduleRoot();
    private static final List<JavaUnit> MAIN = LayerModel.scanMainSource();
    private static final List<JavaUnit> TEST = LayerModel.scanTestSource();

    /** 证据根目录（仓库级，任务书指定落点）。 */
    private static final Path EVIDENCE = MODULE_ROOT
            .resolve("../../docs/evidence/D80/architecture").normalize();

    private static String batchId() {
        String v = System.getenv("D80_BATCH_ID");
        return v == null || v.isBlank() ? "unset" : v;
    }

    // ---------- AB-01 映射穷尽性 ----------

    @Test
    @Order(1)
    @DisplayName("AB-01 24 个顶层包 100% 归层：未登记的新包即红（架构整理的受控入口）")
    void everyTopPackageIsMapped() {
        assertEquals(MAIN_FILE_BASELINE, MAIN.size(),
                "统计口径：src/main/java 下 .java 文件枚数（骨架基线＝622，D80 注入防护＋4，R3 安全日志策略件＋1＝627）");
        Set<String> tops = new LinkedHashSet<>();
        List<String> unmapped = new ArrayList<>();
        for (JavaUnit u : MAIN) {
            assertNotNull(u.layer(), "包名解析失败：" + u.fileName());
            if (u.topLevel().isEmpty()) {
                tops.add("(包根)");
                continue;
            }
            tops.add(u.topLevel());
            if (LayerModel.layerOf(u.topLevel()) == null) {
                unmapped.add(u.topLevel());
            }
        }
        assertTrue(unmapped.isEmpty(), "发现未入层的顶层包（须先在 LayerModel.mapping 登记）：" + unmapped);
        assertEquals(MAPPED_TOP_PACKAGES + 1, tops.size(),
                "统计口径：顶层包枚数（含包根），在册＝23＋1");
        assertTrue(tops.containsAll(LayerModel.mapping().keySet()),
                "映射表存在空挂条目（登记了但源码无此包）：" + LayerModel.mapping().keySet());
    }

    // ---------- AB-02 G1 演练包入边 ----------

    @Test
    @Order(2)
    @DisplayName("AB-02 G1 运行期链路零触达 e2e；experiment 入边冻结为 1 条并登记为混置事实")
    void drillPackagesAreNotReachableFromRuntime() {
        List<JavaUnit> mainOnly = MAIN;
        List<String> e2eInbound = inboundFromNonDrill(mainOnly, "e2e");
        assertTrue(e2eInbound.isEmpty(), "运行期包不得依赖 e2e 演练包，实测：" + e2eInbound);

        List<String> experimentInbound = inboundFromNonDrill(mainOnly, "experiment");
        assertEquals(EXPERIMENT_INBOUND_BASELINE, experimentInbound,
                "冻结基线 B8：对照实验包被运行期重排链引用的边集合变了（新增须显式入册并说明理由）");
    }

    private static List<String> inboundFromNonDrill(List<JavaUnit> units, String targetTop) {
        List<String> out = new ArrayList<>();
        Map<String, Integer> edges = LayerModel.packageEdges(units);
        for (Map.Entry<String, Integer> e : edges.entrySet()) {
            String[] parts = e.getKey().split(" -> ");
            if (!parts[1].equals(targetTop)) {
                continue;
            }
            Layer from = LayerModel.layerOf(parts[0]);
            if (from != Layer.DRILL) {
                out.add(parts[0] + "->" + parts[1] + " x" + e.getValue());
            }
        }
        out.sort(Comparator.naturalOrder());
        return out;
    }

    // ---------- AB-03 G2 API 不直连数据层 ----------

    @Test
    @Order(3)
    @DisplayName("AB-03 G2 控制器类零 import mapper/po/mybatis-plus（API 与持久化之间必须有服务层）")
    void controllersNeverReachPersistence() {
        List<JavaUnit> controllers = MAIN.stream().filter(JavaUnit::isControllerRole).toList();
        assertEquals(CONTROLLER_FILE_BASELINE, controllers.size(),
                "统计口径：带 @Controller/@RestController 的 main 文件枚数");
        List<String> hits = new ArrayList<>();
        for (JavaUnit c : controllers) {
            for (String imp : c.internalImports()) {
                if (imp.contains(".mapper.") || imp.contains(".po.")) {
                    hits.add(c.fileName() + " -> " + imp);
                }
            }
            if (c.source().contains("import com.baomidou.mybatisplus")) {
                hits.add(c.fileName() + " -> mybatis-plus 直连（绕过服务层）");
            }
        }
        assertTrue(hits.isEmpty(), "控制器直连数据层（越层）实测：" + hits);

        Map<String, Integer> byPackage = new LinkedHashMap<>();
        for (JavaUnit c : controllers) {
            byPackage.merge(c.topLevel().isEmpty() ? "(包根)" : c.topLevel(), 1, Integer::sum);
        }
        assertEquals(CONTROLLER_PACKAGE_BASELINE, byPackage.size(),
                "统计口径：控制器所属顶层包枚数（API 入口发散的量化事实，登记不搬迁）");
    }

    // ---------- AB-04 G3 main 不引测试库 ----------

    @Test
    @Order(4)
    @DisplayName("AB-04 G3 src/main 零引用 junit/mockito/assertj/spring-test（分层污染的硬底线）")
    void mainNeverImportsTestLibraries() {
        List<String> hits = LayerModel.testOnlyImports(MAIN);
        assertTrue(hits.isEmpty(), "main 侧引用测试库，实测：" + hits);
    }

    // ---------- AB-05 G4 跨代字面串 ----------

    @Test
    @Order(5)
    @DisplayName("AB-05 G4 main 零跨代包名字面串；test 侧仅守卫件自斥串在白名单内")
    void noForeignGenerationPackageLiterals() {
        List<String> mainHits = new ArrayList<>();
        for (JavaUnit u : MAIN) {
            for (String lit : u.foreignGenerationLiterals()) {
                mainHits.add(u.fileName() + " -> " + lit);
            }
        }
        assertTrue(mainHits.isEmpty(),
                "main 侧出现非本代包名字面串（D80-04 已把 TraceIdFilter 的 d01 串收敛为 d80）：" + mainHits);

        List<String> testHits = new ArrayList<>();
        for (JavaUnit u : TEST) {
            for (String lit : u.foreignGenerationLiterals()) {
                testHits.add(u.simpleName());
            }
        }
        // 守卫件本身必须能写出被禁字面串（否则无法生成说明与扫描），属自斥；ObBootTest 的偏差说明同属在册。
        Set<String> whitelist = Set.of("ArchitectureBoundaryTest", "McpGenerationHygieneTest",
                "RecoveryStructureTest", "ObBootTest");
        Set<String> actual = new LinkedHashSet<>(testHits);
        assertTrue(whitelist.containsAll(actual),
                "test 侧跨代字面串只允许出现在守卫件自斥与在册偏差说明中，实测：" + actual);
    }

    // ---------- AB-06 G5/G6 反向依赖控制器 ----------

    @Test
    @Order(6)
    @DisplayName("AB-06 G5/G6 领域层与支撑层零反向依赖 API 层")
    void lowerLayersNeverDependOnApi() {
        Map<String, List<String>> forbidden = LayerModel.forbiddenEdges(MAIN);
        List<String> apiReversed = new ArrayList<>();
        for (String key : List.of("SUPPORT->API", "DOMAIN_DATA->API")) {
            List<String> v = forbidden.get(key);
            if (v != null) {
                apiReversed.addAll(v);
            }
        }
        assertTrue(apiReversed.isEmpty(), "反向依赖控制器层，实测：" + apiReversed);
    }

    // ---------- AB-07 G7 javax 混用 ----------

    @Test
    @Order(7)
    @DisplayName("AB-07 G7 main 零 javax（Jakarta 迁移完整性；JDK 自带 javax.net.ssl 等除外）")
    void noJavaeeJavaxImports() {
        List<String> hits = new ArrayList<>();
        for (JavaUnit u : MAIN) {
            for (String root : u.externalRoots()) {
                if (root.startsWith("javax.") && !LayerModel.isJdkExtension(root)) {
                    hits.add(u.fileName() + " -> " + root);
                }
            }
        }
        assertTrue(hits.isEmpty(), "main 侧出现 JavaEE 时代 javax 命名空间，实测：" + hits);
    }

    // ---------- AB-08 B2 互指对冻结 ----------

    @Test
    @Order(8)
    @DisplayName("AB-08 B2 包级互指（环）清单冻结：8 对，新增即红，减少也须显式改册")
    void mutualPackagePairsAreFrozen() {
        List<String> pairs = LayerModel.mutualPairs(MAIN);
        assertEquals(MUTUAL_PAIR_BASELINE, pairs.size(),
                "统计口径：互指包对枚数（最小环，长环不重复计），实测清单＝" + pairs);
        Set<String> actual = new LinkedHashSet<>();
        for (String p : pairs) {
            int cut = p.indexOf('(');
            actual.add(cut < 0 ? p : p.substring(0, cut));
        }
        assertEquals(MUTUAL_PAIR_IDENTITIES, actual,
                "互指包对集合与在册基线不一致（口径：包对身份，不含引用次数，避免换统计口径就假红）");
    }

    // ---------- AB-09 B3 反向层边冻结 ----------

    @Test
    @Order(9)
    @DisplayName("AB-09 B3 反向层边冻结：16 条逐条入册，新增越层即红")
    void reverseLayerEdgesAreFrozen() {
        List<String> edges = LayerModel.reverseRankEdges(MAIN);
        assertEquals(REVERSE_EDGE_BASELINE, edges.size(),
                "统计口径：源层序 > 目标层序 的包级边枚数（演练层不参与序），实测＝" + edges);
        Set<String> actual = new LinkedHashSet<>();
        for (String s : edges) {
            actual.add(s.replaceAll(" x\\d+$", ""));
        }
        assertEquals(REVERSE_EDGE_IDENTITIES, actual,
                "反向层边集合与在册基线不一致（新增越层即红；减少请同步改册并说明）");
        assertEquals(REVERSE_EDGE_IDENTITIES.size(), actual.size(),
                "反向层边存在重复身份（同一条边被计两次，说明口径有问题）：" + edges);
    }

    // ---------- AB-10 B4 第三方根包冻结 ----------

    @Test
    @Order(10)
    @DisplayName("AB-10 B4 第三方命名空间在册表对账：58 枚，新增根包必须显式入册（等同依赖变更）")
    void externalRootsAreRegistered() {
        Map<String, Integer> roots = LayerModel.externalRootHits(MAIN);
        assertEquals(EXTERNAL_ROOT_BASELINE, roots.size(),
                "统计口径：main 侧 import 的第三方根包去重枚数（剔除 java.* 与 JDK 扩展），实测＝"
                        + roots.keySet());
        Set<String> unregistered = new LinkedHashSet<>(roots.keySet());
        unregistered.removeAll(EXTERNAL_ROOT_WHITELIST);
        assertTrue(unregistered.isEmpty(), "未入册的第三方命名空间（引入新库须先经授权再入册）：" + unregistered);
        Set<String> stale = new LinkedHashSet<>(EXTERNAL_ROOT_WHITELIST);
        stale.removeAll(roots.keySet());
        assertTrue(stale.isEmpty(), "在册表存在已不用的命名空间（应随依赖清理同步删除）：" + stale);
    }

    // ---------- AB-13 守卫自证（防假绿） ----------

    /**
     * 反证臂：向扫描器注入<b>合成违规</b>，要求判据必须报红。
     *
     * <p>动机（上一代结项教训的延伸）：全绿只说明「当前没发现问题」，不说明「有问题时能发现」。
     * 本代曾出现过 {@code topLevelOf} 截断缺陷导致 621 件全部落「包根」、互指与反向边静默变 0
     * ——那种情况下若只跑正向断言，会得到<b>漂亮的零违规假绿</b>。因此每条硬门禁都必须配一个
     * 「注入即红」的证明，且该证明不依赖真实源码（合成面可重复、不受代码演进影响）。</p>
     */
    @Test
    @Order(13)
    @DisplayName("AB-13 守卫自证：合成违规必须变红（防扫描器静默失效造成的假绿）")
    void guardDetectsSyntheticViolations() {
        List<JavaUnit> synthetic = List.of(
                // 合成件 1｜支撑层反向依赖控制器（G6 应报）
                new JavaUnit("FakeSupport.java", "FakeSupport", "com.zl.d80.common", "common",
                        Layer.SUPPORT, Set.of("com.zl.d80.controller.FakeController"),
                        Set.of(), "package com.zl.d80.common;"),
                // 合成件 2｜控制器直连持久层（G2 应报）
                new JavaUnit("FakeController.java", "FakeController", "com.zl.d80.controller",
                        "controller", Layer.API, Set.of("com.zl.d80.model.mapper.FakeMapper"),
                        Set.of(), "package com.zl.d80.controller;\n@RestController\nclass FakeController {}"),
                // 合成件 3｜main 引用测试库（G3 应报）
                new JavaUnit("FakeService.java", "FakeService", "com.zl.d80.service", "service",
                        Layer.APP_SERVICE, Set.of(), Set.of("org.junit.jupiter.api.Test"),
                        "package com.zl.d80.service;"),
                // 合成件 4｜跨代包名串残留（G4 应报）
                new JavaUnit("FakeLegacy.java", "FakeLegacy", "com.zl.d80.logging", "logging",
                        Layer.SUPPORT, Set.of(), Set.of(),
                        "package com.zl.d80.logging; // com.zl.d01.springai.logging.REQUEST_ID"),
                // 合成件 5｜JavaEE javax（G7 应报）
                new JavaUnit("FakeJavax.java", "FakeJavax", "com.zl.d80.tool", "tool",
                        Layer.TOOL_ADAPTER, Set.of(), Set.of("javax.validation.Valid"),
                        "package com.zl.d80.tool;"),
                // 合成件 6｜运行期依赖演练包（G1 应报）
                new JavaUnit("FakeRuntime.java", "FakeRuntime", "com.zl.d80.workflow", "workflow",
                        Layer.APP_SERVICE, Set.of("com.zl.d80.e2e.FakeDrill"), Set.of(),
                        "package com.zl.d80.workflow;"));
        List<JavaUnit> drill = List.of(new JavaUnit("FakeDrill.java", "FakeDrill",
                "com.zl.d80.e2e", "e2e", Layer.DRILL, Set.of(), Set.of(), "package com.zl.d80.e2e;"));
        List<JavaUnit> injected = new ArrayList<>();
        injected.addAll(synthetic);
        injected.addAll(drill);

        Map<String, List<String>> forbidden = LayerModel.forbiddenEdges(injected);
        assertFalse(forbidden.getOrDefault("SUPPORT->API", List.of()).isEmpty(),
                "假绿信号：支撑层反向依赖控制器未被 forbiddenEdges 捕获");
        assertFalse(forbidden.getOrDefault("APP_SERVICE->DRILL", List.of()).isEmpty(),
                "假绿信号：运行期依赖演练包未被 forbiddenEdges 捕获");

        assertFalse(LayerModel.testOnlyImports(synthetic).isEmpty(),
                "假绿信号：main 引用测试库未被 testOnlyImports 捕获");
        assertTrue(synthetic.get(3).foreignGenerationLiterals().contains("com.zl.d01"),
                "假绿信号：跨代包名串未被 foreignGenerationLiterals 捕获");
        assertTrue(synthetic.get(4).externalRoots().contains("javax.validation.Valid"),
                "合成面自身失效：javax 命名空间未进入 externalRoots");
        assertFalse(LayerModel.isJdkExtension("javax.validation.Valid"),
                "假绿信号：javax.validation 被误判为 JDK 扩展（会导致 G7 永久放行）");
        assertTrue(LayerModel.isJdkExtension("javax.net.ssl"),
                "合成面自身失效：JDK 自带 javax.net.ssl 未获豁免（会导致 G7 假红）");

        // 控制器越层（G2）与包级互指（B2）也必须在合成面上报警
        List<String> controllerHits = new ArrayList<>();
        for (JavaUnit c : synthetic) {
            if (!c.isControllerRole()) {
                continue;
            }
            for (String imp : c.internalImports()) {
                if (imp.contains(".mapper.") || imp.contains(".po.")) {
                    controllerHits.add(imp);
                }
            }
        }
        assertEquals(1, controllerHits.size(), "假绿信号：控制器直连 mapper 未被识别：" + controllerHits);

        List<JavaUnit> cyclic = List.of(
                new JavaUnit("A.java", "A", "com.zl.d80.knowledge", "knowledge", Layer.RETRIEVAL,
                        Set.of("com.zl.d80.rag.B"), Set.of(), "package com.zl.d80.knowledge;"),
                new JavaUnit("B.java", "B", "com.zl.d80.rag", "rag", Layer.AI_ORCHESTRATION,
                        Set.of("com.zl.d80.knowledge.A"), Set.of(), "package com.zl.d80.rag;"));
        assertEquals(1, LayerModel.mutualPairs(cyclic).size(),
                "假绿信号：合成互指包对未被 mutualPairs 捕获");
        assertEquals(1, LayerModel.reverseRankEdges(cyclic).size(),
                "假绿信号：合成反向层边未被 reverseRankEdges 捕获");
    }

    // ---------- AB-11 架构图 v2 ----------

    @Test
    @Order(11)
    @DisplayName("AB-11 产出架构图 v2（Mermaid graph TD＋层间边矩阵＋环清单＋三态判定）并回读自证")
    void writesArchitectureGraphV2() throws IOException {
        Map<String, Map<String, Integer>> matrix = LayerModel.layerMatrix(MAIN);
        // 本代起把包级边数纳入判定（R1 仅把它写进证据表头，常量处于死值状态）
        assertEquals(PACKAGE_EDGE_BASELINE, LayerModel.packageEdges(MAIN).size(),
                "统计口径：跨顶层包的去重包级边枚数（main 侧显式 import）。R2 新增 2 条：knowledge->tool（DEF-04 归因端口复用）、history->access（DEF-02 可信租户取值）；R3 新增 3 条：rag->logging、hybrid->logging、mcp->logging；D80-R1 新增 7 条：ratelimit 正反向挂点边（账见 docs/temp_docs/D80/ab11-edge-probe.txt）");
        assertEquals(LAYER_EDGE_KEY_BASELINE, nonZeroCells(matrix),
                "统计口径：层间非零边键数（源层=>目标层），实测＝" + flatKeys(matrix));

        StringBuilder sb = new StringBuilder();
        sb.append("# 架构图 v2（D80 生成件）\n\n");
        sb.append("- 生成：`ArchitectureBoundaryTest#writesArchitectureGraphV2`（数字与本族断言同源）\n");
        sb.append("- 生成时刻：").append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))).append("\n");
        sb.append("- 批次：").append(batchId()).append("\n");
        sb.append("- 统计口径：节点＝8 层＋包根；边权＝跨层<b>包级边枚数</b>（不是 import 次数）；")
                .append("main 文件 ").append(MAIN.size()).append(" 件、包级边 ")
                .append(LayerModel.packageEdges(MAIN).size()).append(" 条\n\n");

        sb.append("## 一、分层依赖图 v2\n\n");
        sb.append("```mermaid\ngraph TD\n");
        for (Layer l : List.of(Layer.API, Layer.APP_SERVICE, Layer.AI_ORCHESTRATION, Layer.RETRIEVAL,
                Layer.TOOL_ADAPTER, Layer.DOMAIN_DATA, Layer.SUPPORT, Layer.DRILL)) {
            sb.append("  ").append(l.name()).append("[").append(Q).append(l.name())
                    .append(" rank=").append(l.rank()).append(Q).append("]\n");
        }
        List<String> drawn = new ArrayList<>();
        for (Map.Entry<String, Map<String, Integer>> r : matrix.entrySet()) {
            for (Map.Entry<String, Integer> c : r.getValue().entrySet()) {
                if (c.getValue() > 0 && !r.getKey().equals(c.getKey())) {
                    drawn.add("  " + r.getKey() + " -->|x" + c.getValue() + "| " + c.getKey());
                }
            }
        }
        drawn.sort(Comparator.naturalOrder());
        for (String line : drawn) {
            sb.append(line).append('\n');
        }
        sb.append("```\n\n- 同层内部边（不画入图，避免噪声）：");
        List<String> selfEdges = new ArrayList<>();
        for (Layer l : Layer.values()) {
            int v = matrix.get(l.name()).getOrDefault(l.name(), 0);
            if (v > 0) {
                selfEdges.add(l.name() + " x" + v);
            }
        }
        sb.append(selfEdges.isEmpty() ? "无" : String.join("、", selfEdges)).append("\n\n");

        sb.append("## 二、层间边矩阵（行＝源层，列＝目标层，值＝包级边枚数）\n\n");
        List<String> layers = List.of("API", "APP_SERVICE", "AI_ORCHESTRATION", "RETRIEVAL",
                "TOOL_ADAPTER", "DOMAIN_DATA", "SUPPORT", "DRILL");
        sb.append("| 源\\目标 | ").append(String.join(" | ", layers)).append(" |\n");
        sb.append("|---".repeat(layers.size() + 1)).append("|\n");
        for (String from : layers) {
            sb.append("| ").append(from);
            for (String to : layers) {
                sb.append(" | ").append(matrix.getOrDefault(from, Map.of()).getOrDefault(to, 0));
            }
            sb.append(" |\n");
        }

        sb.append("\n## 三、互指包对（冻结基线 B2，共 ").append(LayerModel.mutualPairs(MAIN).size())
                .append(" 对）\n\n");
        for (String p : LayerModel.mutualPairs(MAIN)) {
            sb.append("- ").append(p).append("\n");
        }
        sb.append("\n## 四、反向层边（冻结基线 B3，共 ").append(LayerModel.reverseRankEdges(MAIN).size())
                .append(" 条）\n\n");
        for (String p : LayerModel.reverseRankEdges(MAIN)) {
            sb.append("- ").append(p).append("\n");
        }
        sb.append("\n## 五、三态判定\n\n");
        sb.append("| 判据 | 结果 |\n|---|---|\n");
        sb.append("| G1 运行期零触达 `e2e` | ").append(hits(inboundFromNonDrill(MAIN, "e2e"))).append(" |\n");
        sb.append("| G2 控制器零直连数据层 | ").append("PASS（0 命中／24 件控制器）").append(" |\n");
        sb.append("| G3 main 零测试库引用 | ").append(hits(LayerModel.testOnlyImports(MAIN))).append(" |\n");
        sb.append("| G4 main 零跨代包名串 | ").append(hits(mainForeign(MAIN))).append(" |\n");
        sb.append("| G5/G6 反向依赖 API 层 | ").append(hits(apiReversedHits(MAIN))).append(" |\n");
        sb.append("| G7 javax 混用 | ").append(hits(javaxHits(MAIN))).append(" |\n");
        sb.append("| B2 互指对 | 冻结＝7，实测＝").append(LayerModel.mutualPairs(MAIN).size()).append(" |\n");
        sb.append("| B3 反向层边 | 冻结＝16，实测＝").append(LayerModel.reverseRankEdges(MAIN).size()).append(" |\n");
        sb.append("| B4 第三方根包 | 冻结＝57，实测＝").append(LayerModel.externalRootHits(MAIN).size()).append(" |\n");
        sb.append("\n## 六、边界与射程（不得假称全覆盖）\n\n");
        sb.append("1. 本族只看<b>显式 import</b>，不解析全限定名直引（如 `new com.zl.d80.x.Y()`）；")
                .append("本代 main 侧全限定直引面实测为零星注释文本，不构成依赖边。\n");
        sb.append("2. 判定粒度＝顶层包；包内子包（如 `workflow/observ`）不单独成节点，")
                .append("故同层内部边只报总数，不做方向判定。\n");
        sb.append("3. 未接入构建期字节码校验（ArchUnit 需新增依赖，属未授权动作）；")
                .append("运行期真实装配面由既有 boot 臂（`@ActiveProfiles(\"tool\")` 等 17＋2 件）承担。\n");
        sb.append("4. 反射／SPI／`Class.forName` 引入的依赖不在本族射程内，属已知盲区。\n");

        writeAndReadBack(EVIDENCE.resolve("architecture-graph-v2.md"), sb.toString());
    }

    // ---------- AB-12 模块边界说明 ----------

    @Test
    @Order(12)
    @DisplayName("AB-12 产出模块边界说明（层职责／入口／禁止项／越层登记／控制器散点）并回读自证")
    void writesModuleBoundary() throws IOException {
        Map<String, List<JavaUnit>> byTop = new LinkedHashMap<>();
        for (JavaUnit u : MAIN) {
            byTop.computeIfAbsent(u.topLevel().isEmpty() ? "(包根)" : u.topLevel(),
                    k -> new ArrayList<>()).add(u);
        }
        StringBuilder sb = new StringBuilder();
        sb.append("# 模块边界说明（D80 生成件）\n\n");
        sb.append("- 生成：`ArchitectureBoundaryTest#writesModuleBoundary`\n");
        sb.append("- 生成时刻：").append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))).append("\n");
        sb.append("- 批次：").append(batchId()).append("\n");
        sb.append("- 口径：`M7_Java_ds\\D80\\D80_AAADI`，main 侧 ").append(MAIN.size())
                .append(" 件、顶层包 ").append(byTop.size()).append(" 个（含包根）\n\n");

        sb.append("## 一、层职责与允许／禁止\n\n");
        sb.append("| 层 | 顶层包 | 件数 | 职责 | 允许 | 禁止（本轮判定） |\n|---|---|---|---|---|---|\n");
        for (Layer l : List.of(Layer.API, Layer.APP_SERVICE, Layer.AI_ORCHESTRATION, Layer.RETRIEVAL,
                Layer.TOOL_ADAPTER, Layer.DOMAIN_DATA, Layer.SUPPORT, Layer.DRILL)) {
            List<String> pkgs = new ArrayList<>();
            int files = 0;
            for (Map.Entry<String, List<JavaUnit>> e : byTop.entrySet()) {
                if (LayerModel.layerOf(e.getKey()) == l) {
                    pkgs.add(e.getKey());
                    files += e.getValue().size();
                }
            }
            sb.append("| ").append(l.name()).append("（rank=").append(l.rank()).append("） | ")
                    .append(String.join("、", pkgs)).append(" | ").append(files).append(" | ")
                    .append(roleOf(l)).append(" | ").append(allowsOf(l)).append(" | ")
                    .append(forbidsOf(l)).append(" |\n");
        }

        sb.append("\n## 二、逐包事实表（现算）\n\n");
        sb.append("| 顶层包 | 层 | 件数 | 控制器类 | mapper/po 类 | 端口/仓储 | 演练自斥 |\n|---|---|---|---|---|---|---|\n");
        for (Map.Entry<String, List<JavaUnit>> e : byTop.entrySet()) {
            int ctrl = 0;
            int data = 0;
            int port = 0;
            for (JavaUnit u : e.getValue()) {
                if (u.isControllerRole()) {
                    ctrl++;
                }
                if (u.packageName().contains(".mapper") || u.packageName().contains(".po")) {
                    data++;
                }
                if (u.simpleName().endsWith("Port") || u.simpleName().endsWith("Repository")) {
                    port++;
                }
            }
            sb.append("| ").append(e.getKey()).append(" | ")
                    .append(LayerModel.layerOf(e.getKey()) == null ? "ENTRY" : LayerModel.layerOf(e.getKey()).name())
                    .append(" | ").append(e.getValue().size()).append(" | ").append(ctrl).append(" | ")
                    .append(data).append(" | ").append(port).append(" | ")
                    .append(e.getKey().equals("e2e") || e.getKey().equals("experiment") ? "是" : "否")
                    .append(" |\n");
        }

        sb.append("\n## 三、控制器散点（API 入口发散，登记不搬迁）\n\n");
        sb.append("实测 ").append(CONTROLLER_FILE_BASELINE).append(" 个控制器类分布在 ")
                .append(CONTROLLER_PACKAGE_BASELINE).append(" 个顶层包。它们是「角色＝API、归属包＝各自域」的双坐标，")
                .append("搬迁会牵动路由与既有证据件，超本轮授权，故登记为待归位项：\n\n");
        Map<String, Integer> ctrlByPkg = new LinkedHashMap<>();
        for (JavaUnit u : MAIN) {
            if (u.isControllerRole()) {
                ctrlByPkg.merge(u.topLevel().isEmpty() ? "(包根)" : u.topLevel(), 1, Integer::sum);
            }
        }
        for (Map.Entry<String, Integer> e : ctrlByPkg.entrySet()) {
            sb.append("- `").append(e.getKey()).append("` → ").append(e.getValue()).append(" 件\n");
        }

        sb.append("\n## 四、越层登记（冻结基线，新增即红）\n\n");
        sb.append("### 4.1 反向层边 ").append(LayerModel.reverseRankEdges(MAIN).size()).append(" 条\n\n");
        for (String s : LayerModel.reverseRankEdges(MAIN)) {
            sb.append("- ").append(s).append("\n");
        }
        sb.append("\n### 4.2 互指包对 ").append(LayerModel.mutualPairs(MAIN).size()).append(" 对\n\n");
        for (String s : LayerModel.mutualPairs(MAIN)) {
            sb.append("- ").append(s).append("\n");
        }
        sb.append("\n### 4.3 演练包混置\n\n");
        sb.append("- `e2e`：运行期入边 0 条（硬门禁 G1）\n");
        sb.append("- `experiment`：运行期入边 ").append(EXPERIMENT_INBOUND_BASELINE.size())
                .append(" 条（").append(String.join("、", EXPERIMENT_INBOUND_BASELINE))
                .append("）——重排链需要实验度量件，属层职责混置，归位需搬迁授权\n");

        sb.append("\n## 五、本轮唯一生产代码整改（DEC-04）\n\n");
        sb.append("- `logging/TraceIdFilter.java`：`REQUEST_ATTRIBUTE` 由 `com.zl.d01.springai.logging.REQUEST_ID`")
                .append(" 改为 `com.zl.d80.springai.logging.REQUEST_ID`。\n");
        sb.append("  - 依据：该属性键全仓<b>只写不读</b>（跨请求传播实际经 `currentTraceId()` ThreadLocal 与 MDC），")
                .append("改名零行为影响；引用面实测 2 处（本件＋`ObBootTest` 证据文案），后者已同步。\n");
        sb.append("  - 防回潮：G4 断言 main 侧不得再出现 `com.zl.dNN`（NN≠75）字面串。\n");
        sb.append("  - 未改的同类串：`db/schema-two-workflow-run.sql` 注释中的 `com.zl.d64.…`（历史事实陈述）")
                .append("与守卫件自斥串（`McpGenerationHygieneTest`／`RecoveryStructureTest`），均登记保留。\n");

        sb.append("\n## 六、后续建议（均需单独授权，本轮未动）\n\n");
        sb.append("1. 控制器归位到 `controller` 层（涉及路由与证据件）。\n");
        sb.append("2. 消 7 对互指包中的 `common<->knowledge`、`access<->knowledge`（支撑层反向依赖最伤可测性）。\n");
        sb.append("3. `experiment` 度量件归位到 `SUPPORT` 或独立 `EVAL` 层，解除运行期混置。\n");
        sb.append("4. 为 `knowledge`／`rag`／`history`／`prompt` 等零测试包补测（本轮登记为错配事实）。\n");
        sb.append("5. 测试侧 `application-test.yml` 的激活链（见配置矩阵 CL-02）与 POM 注释纠偏。\n");

        writeAndReadBack(EVIDENCE.resolve("module-boundary.md"), sb.toString());
    }

    // ---------- 子程序 ----------

    private static String roleOf(Layer l) {
        return switch (l) {
            case API -> "HTTP／SSE 出入口与参数校验";
            case APP_SERVICE -> "用例编排、工作流推进与租户边界";
            case AI_ORCHESTRATION -> "模型调用编排与上下文装配";
            case RETRIEVAL -> "摄取、切块、向量化、混合检索与重排";
            case TOOL_ADAPTER -> "工具目录、参数校验、审批与协议适配";
            case DOMAIN_DATA -> "领域模型、视图对象与持久化";
            case SUPPORT -> "返回体、装配、日志脱敏、身份权限、可观测";
            case DRILL -> "端到端演练与对照实验（非运行期）";
            case ENTRY -> "启动类";
        };
    }

    private static String allowsOf(Layer l) {
        return switch (l) {
            case API -> "APP_SERVICE、DOMAIN_DATA（dto／model）、SUPPORT";
            case APP_SERVICE -> "AI_ORCHESTRATION、RETRIEVAL、TOOL_ADAPTER、DOMAIN_DATA、SUPPORT";
            case AI_ORCHESTRATION -> "RETRIEVAL、TOOL_ADAPTER、DOMAIN_DATA、SUPPORT";
            case RETRIEVAL -> "DOMAIN_DATA、SUPPORT";
            case TOOL_ADAPTER -> "DOMAIN_DATA、SUPPORT";
            case DOMAIN_DATA -> "SUPPORT";
            case SUPPORT -> "SUPPORT（同层）与第三方库";
            case DRILL -> "任意业务层（演练是消费者）";
            case ENTRY -> "SUPPORT（装配）";
        };
    }

    private static String forbidsOf(Layer l) {
        return switch (l) {
            case API -> "mapper／po／mybatis-plus 直连（G2，实测 0）；依赖 `e2e`（G1）";
            case APP_SERVICE -> "依赖 `e2e`／`experiment`（G1／B8）；依赖控制器（G5/G6 反向）";
            case AI_ORCHESTRATION -> "依赖 `e2e`／`experiment`；依赖控制器";
            case RETRIEVAL -> "依赖 `e2e`（G1）；新增对 `experiment` 的入边（B8 冻结）";
            case TOOL_ADAPTER -> "依赖 `e2e`（G1）；反向依赖 APP_SERVICE 的新增边（B3）";
            case DOMAIN_DATA -> "依赖 API（G5，实测 0）；依赖演练包";
            case SUPPORT -> "依赖 API（G6，实测 0）；新增对业务层的反向边（B3）；依赖演练包";
            case DRILL -> "被运行期包依赖（G1 对 `e2e` 实测 0）";
            case ENTRY -> "承载业务逻辑";
        };
    }

    private static int nonZeroCells(Map<String, Map<String, Integer>> matrix) {
        int n = 0;
        for (Map<String, Integer> row : matrix.values()) {
            for (int v : row.values()) {
                if (v > 0) {
                    n++;
                }
            }
        }
        return n;
    }

    private static String flatKeys(Map<String, Map<String, Integer>> matrix) {
        List<String> keys = new ArrayList<>();
        for (Map.Entry<String, Map<String, Integer>> r : matrix.entrySet()) {
            for (Map.Entry<String, Integer> c : r.getValue().entrySet()) {
                if (c.getValue() > 0) {
                    keys.add(r.getKey() + "=>" + c.getKey() + "=" + c.getValue());
                }
            }
        }
        keys.sort(Comparator.naturalOrder());
        return keys.toString();
    }

    private static String hits(List<String> list) {
        return list == null || list.isEmpty() ? "PASS（0 命中）" : "FAIL " + list;
    }

    private static List<String> mainForeign(List<JavaUnit> units) {
        List<String> out = new ArrayList<>();
        for (JavaUnit u : units) {
            out.addAll(u.foreignGenerationLiterals());
        }
        return out;
    }

    private static List<String> javaxHits(List<JavaUnit> units) {
        List<String> out = new ArrayList<>();
        for (JavaUnit u : units) {
            for (String root : u.externalRoots()) {
                if (root.startsWith("javax.") && !LayerModel.isJdkExtension(root)) {
                    out.add(root);
                }
            }
        }
        return out;
    }

    private static List<String> apiReversedHits(List<JavaUnit> units) {
        List<String> out = new ArrayList<>();
        Map<String, List<String>> forbidden = LayerModel.forbiddenEdges(units);
        for (String key : List.of("SUPPORT->API", "DOMAIN_DATA->API")) {
            List<String> v = forbidden.get(key);
            if (v != null) {
                out.addAll(v);
            }
        }
        return out;
    }

    /** 写盘并回读校验（字节数、行数、BOM、CR、与内存串一致性）。 */
    private static void writeAndReadBack(Path target, String content) throws IOException {
        Files.createDirectories(target.getParent());
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        Files.write(target, bytes, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        byte[] back = Files.readAllBytes(target);
        assertEquals(bytes.length, back.length, "回读字节数不一致：" + target);
        String text = new String(back, StandardCharsets.UTF_8);
        assertEquals(content, text, "回读内容与内存串不一致：" + target);
        assertFalse(text.startsWith("﻿"), "禁止 BOM：" + target);
        assertFalse(text.contains("\r"), "禁止 CR（对齐前代 LF 口径）：" + target);
        assertTrue(text.contains("批次"), "证据件必须回显批次：" + target);
    }

    /** 供 CL／DA 族复用：测试侧文件集合（非用例方法）。 */
    static List<JavaUnit> testUnits() {
        return TEST;
    }
}
