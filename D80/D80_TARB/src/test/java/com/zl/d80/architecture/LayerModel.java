package com.zl.d80.architecture;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * D80 层模型与源码扫描支撑件（非测试类，不计入用例数）。
 *
 * <p><b>为什么放在测试侧</b>：本代主题是「架构整理与配置分层」，其权威产物是<b>可判定的边界</b>
 * 而不是运行期组件。若在 {@code src/main} 新建一个无人调用的「架构件」，它就变成第二份
 * 需要人工维护的真相——D73-R1 已实测过同类断轴（台账在 main 零调用方，导致观测面全 false）。
 * 故层映射、方向矩阵与扫描器全部落测试侧，由守卫断言与证据件共同消费（DEC-02）。</p>
 *
 * <p><b>判定粒度＝顶层包</b>（{@code com.zl.d80.<包>}）。实测 24 个顶层包 100% 可无歧义归层，
 * 与「不为分层搬代码」的任务书约束同向：包内类不搬迁也能把边界判清楚。</p>
 *
 * @author 项目迭代（D80：架构整理与配置分层）
 */
public final class LayerModel {

    /** 层。rank 越小越靠外（API），越大越靠内（支撑）；DRILL 为运行期外集合。 */
    public enum Layer {
        /** HTTP／SSE 出入口。 */
        API(1),
        /** 用例编排与工作流推进。 */
        APP_SERVICE(2),
        /** 模型调用编排与提示词装配。 */
        AI_ORCHESTRATION(3),
        /** 摄取、切块、向量化、混合检索与重排。 */
        RETRIEVAL(4),
        /** 工具目录、审批与协议适配。 */
        TOOL_ADAPTER(5),
        /** 领域模型、视图对象与持久化。 */
        DOMAIN_DATA(6),
        /** 统一返回体、装配、日志、权限与可观测。 */
        SUPPORT(7),
        /** 端到端演练与对照实验（非运行期链路）。 */
        DRILL(8),
        /** 启动类所在包根。 */
        ENTRY(0);

        private final int rank;

        Layer(int rank) {
            this.rank = rank;
        }

        public int rank() {
            return rank;
        }
    }

    /** 包根前缀（本代唯一合法命名空间）。 */
    public static final String PACKAGE_ROOT = "com.zl.d80";

    /** 顶层包 → 层（穷尽 23 个顶层包；新包未入册即红，这是架构整理的受控入口）。 */
    private static final Map<String, Layer> MAPPING = buildMapping();

    /**
     * 硬门禁方向（实测必须 0 命中，非 0 即红）。
     *
     * <p>口径说明：这里只放<b>语义上确实不该发生</b>的方向，不放「理想分层但现状有 16 条反向边」
     * 的那一类——后者若也写成硬门禁，要么本轮就得搬代码（任务书禁止），要么就得把断言改成
     * 「已知违规数」，两者都不如直接分两类清楚：硬门禁＝0 容忍，冻结基线＝现算锁数。</p>
     */
    private static final Set<String> FORBIDDEN_DIRECTIONS = Set.of(
            "SUPPORT->API",       // 支撑件反向依赖控制器
            "DOMAIN_DATA->API",   // 领域／数据层反向依赖控制器
            "APP_SERVICE->DRILL", // 运行期用例编排不得触达演练件
            "RETRIEVAL->DRILL",
            "TOOL_ADAPTER->DRILL",
            "AI_ORCHESTRATION->DRILL",
            "DOMAIN_DATA->DRILL",
            "SUPPORT->DRILL",
            "API->DRILL");

    /**
     * JDK 自带扩展命名空间（不是第三方构件，不计入依赖在册表）。
     *
     * <p>{@code javax.net.ssl} 等仍留在 JDK 里，与「javax→jakarta 迁移」无关；把它们算成
     * 第三方根包会让 H6 的 javax 门禁变成假阳性。</p>
     */
    private static final Set<String> JDK_EXTENSION_ROOTS = Set.of(
            "javax.net.ssl", "javax.net", "javax.crypto", "javax.imageio", "javax.sound",
            "javax.sql", "javax.naming", "javax.management", "javax.xml", "javax.security");

    /** 测试运行期库的包根（main 侧出现即红）。 */
    private static final Set<String> TEST_ONLY_ROOTS = Set.of(
            "org.junit", "org.mockito", "org.assertj", "org.opentest4j", "org.apiguardian",
            "org.springframework.test", "org.springframework.boot.test", "net.bytebuddy",
            "org.objenesis", "org.hamcrest", "org.skyscreamer", "org.xmlunit", "com.jayway.jsonpath");

    private LayerModel() {
    }

    /** 只读映射表（供文档与断言共同引用，避免两处口径）。 */
    public static Map<String, Layer> mapping() {
        return MAPPING;
    }

    /** 顶层包名（不含包根）→ 层；未登记返回 {@code null}。 */
    public static Layer layerOf(String topLevelPackage) {
        if (topLevelPackage == null || topLevelPackage.isEmpty()) {
            return Layer.ENTRY;
        }
        return MAPPING.get(topLevelPackage);
    }

    /** 完整包名 → 顶层包名（{@code com.zl.d80.knowledge.chunking} ⇒ {@code knowledge}）。 */
    public static String topLevelOf(String fullPackage) {
        if (fullPackage == null || !fullPackage.startsWith(PACKAGE_ROOT + ".")) {
            return "";
        }
        String rest = fullPackage.substring(PACKAGE_ROOT.length() + 1);
        if (rest.isEmpty()) {
            return "";
        }
        int dot = rest.indexOf('.');
        return dot < 0 ? rest : rest.substring(0, dot);
    }

    /** 完整包名 → 层（非本代包返回 {@code null}）。 */
    public static Layer layerOfFullPackage(String fullPackage) {
        return layerOf(topLevelOf(fullPackage));
    }

    /** 禁止方向集合（只读）。 */
    public static Set<String> forbiddenDirections() {
        return FORBIDDEN_DIRECTIONS;
    }

    /** 一个源码文件的扫描结果。 */
    public record JavaUnit(String fileName,
                           String simpleName,
                           String packageName,
                           String topLevel,
                           Layer layer,
                           Set<String> internalImports,
                           Set<String> externalRoots,
                           String source) {

        /**
         * 该文件内出现的「非本代」包名引用（{@code com.zl.dNN}，NN≠76）。
         *
         * <p><b> 迁移 pin 校准（D80-01）</b>：本件自上一代模块 {@code D75/D75_PLE_AOACL} 骨架
         * 迁移时，包根已全量由上一代改写为本代 {@code com.zl.d80}，但本行的<b>负向前瞻字面量
         * 仍是上一代编号</b>——于是本代的每一个包名引用都被判成「跨代串」，
         * AB-05 恒红（基线实测：1193 例中该臂唯一失败项，命中清单为 main 侧逐文件的自包引用）。
         * 这属判据未随代际更新，不是真实夹带；修正方式是把排除值改成本代 76，
         * 判定语义（只放行本代）保持不变。本件 javadoc 因此<b>不得写出被禁字面串</b>，
         * 提及上一代包名时一律省略前缀。</p>
         */
        public List<String> foreignGenerationLiterals() {
            List<String> out = new ArrayList<>();
            // D80-R1 修：D80-04 改代（d79→d80）时本守卫自斥串漏同步，致 main 全量本代字面
            // 串被判跨代（full-01 暴露）；语义=排除本代（d80），任何其它 dXX 字面串违规。
            Matcher m = Pattern.compile("com\\.zl\\.d(?!80)\\d{2}").matcher(source);
            while (m.find()) {
                out.add(m.group());
            }
            return out;
        }

        /** 是否为控制器角色（类级判据，与包级归属并行）。 */
        public boolean isControllerRole() {
            return source.contains("@RestController") || source.contains("@Controller");
        }
    }

    /** 模块根（surefire 的工作目录即模块根；此处显式校验，路径不对时立即报错而非静默空扫）。 */
    public static Path moduleRoot() {
        Path dir = Path.of("").toAbsolutePath();
        for (int i = 0; i < 6 && dir != null; i++) {
            if (Files.isDirectory(dir.resolve("src/main/java"))
                    && Files.isRegularFile(dir.resolve("pom.xml"))) {
                return dir;
            }
            dir = dir.getParent();
        }
        throw new IllegalStateException("AB 扫描根定位失败：未找到含 src/main/java 与 pom.xml 的模块根，起始＝"
                + Path.of("").toAbsolutePath());
    }

    /** 扫 {@code src/main/java} 全部 Java 文件。 */
    public static List<JavaUnit> scanMainSource() {
        return scan(moduleRoot().resolve("src/main/java"), PACKAGE_ROOT);
    }

    /** 扫 {@code src/test/java} 全部 Java 文件。 */
    public static List<JavaUnit> scanTestSource() {
        return scan(moduleRoot().resolve("src/test/java"), PACKAGE_ROOT);
    }

    private static List<JavaUnit> scan(Path sourceRoot, String rootPackage) {
        if (!Files.isDirectory(sourceRoot)) {
            throw new IllegalStateException("扫描根不存在：" + sourceRoot);
        }
        List<JavaUnit> units = new ArrayList<>();
        Pattern pkg = Pattern.compile("(?m)^\\s*package\\s+([\\w.]+)\\s*;");
        Pattern imp = Pattern.compile("(?m)^\\s*import\\s+(?:static\\s+)?([\\w.]+(?:\\.\\*)?)\\s*;");
        try (var stream = Files.walk(sourceRoot)) {
            List<Path> files = stream.filter(p -> p.toString().endsWith(".java")).sorted().toList();
            for (Path f : files) {
                String text = Files.readString(f, StandardCharsets.UTF_8);
                Matcher pm = pkg.matcher(text);
                String packageName = pm.find() ? pm.group(1) : "";
                Set<String> internal = new LinkedHashSet<>();
                Set<String> external = new LinkedHashSet<>();
                Matcher im = imp.matcher(text);
                while (im.find()) {
                    String target = im.group(1);
                    if (target.startsWith(rootPackage + ".")) {
                        int lastDot = target.lastIndexOf('.');
                        String targetPackage = lastDot < 0 ? "" : target.substring(0, lastDot);
                        if (!targetPackage.equals(packageName)) {
                            internal.add(targetPackage);
                        }
                    } else if (!target.startsWith("java.") && !isJdkExtension(topThree(target))) {
                        external.add(topThree(target));
                    }
                }
                String name = f.getFileName().toString();
                units.add(new JavaUnit(f.toString(), name.substring(0, name.length() - 5),
                        packageName, topLevelOf(packageName), layerOfFullPackage(packageName),
                        internal, external, text));
            }
        } catch (IOException e) {
            throw new UncheckedIOException("源码扫描失败：" + sourceRoot, e);
        }
        if (units.size() < 100) {
            throw new IllegalStateException("扫描结果异常（口径：.java 文件数）＝" + units.size()
                    + "，根＝" + sourceRoot + "；拒绝在空面上给出「全绿」结论");
        }
        return units;
    }

    private static String topThree(String fqcn) {
        String[] parts = fqcn.split("\\.");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(3, parts.length); i++) {
            if (i > 0) {
                sb.append('.');
            }
            sb.append(parts[i]);
        }
        return sb.toString();
    }

    /**
     * 包级依赖边：{@code 源顶层包 -> 目标顶层包 -> 引用次数}（保持插入序，便于文档逐条对账）。
     */
    public static Map<String, Integer> packageEdges(List<JavaUnit> units) {
        Map<String, Integer> edges = new LinkedHashMap<>();
        for (JavaUnit u : units) {
            if (u.topLevel().isEmpty()) {
                continue;
            }
            for (String target : u.internalImports()) {
                String toTop = topLevelOf(target);
                if (toTop.isEmpty() || toTop.equals(u.topLevel())) {
                    continue;
                }
                String key = u.topLevel() + " -> " + toTop;
                edges.merge(key, 1, Integer::sum);
            }
        }
        return edges;
    }

    /** 层间边矩阵：{@code 源层 -> 目标层 -> 包级边数}。 */
    public static Map<String, Map<String, Integer>> layerMatrix(List<JavaUnit> units) {
        Map<String, Integer> edges = packageEdges(units);
        Map<String, Map<String, Integer>> matrix = new LinkedHashMap<>();
        for (Layer l : Layer.values()) {
            matrix.put(l.name(), new LinkedHashMap<>());
        }
        for (Map.Entry<String, Integer> e : edges.entrySet()) {
            String[] parts = e.getKey().split(" -> ");
            Layer from = layerOf(parts[0]);
            Layer to = layerOf(parts[1]);
            if (from == null || to == null) {
                continue;
            }
            matrix.get(from.name()).merge(to.name(), e.getValue(), Integer::sum);
        }
        return matrix;
    }

    /** 违规边清单：{@code 源层->目标层} 命中 {@link #FORBIDDEN_DIRECTIONS}，元素为 {@code 源包->目标包 x次数}。 */
    public static Map<String, List<String>> forbiddenEdges(List<JavaUnit> units) {
        Map<String, Integer> edges = packageEdges(units);
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> e : edges.entrySet()) {
            String[] parts = e.getKey().split(" -> ");
            Layer from = layerOf(parts[0]);
            Layer to = layerOf(parts[1]);
            if (from == null || to == null) {
                continue;
            }
            String direction = from.name() + "->" + to.name();
            if (FORBIDDEN_DIRECTIONS.contains(direction)) {
                out.computeIfAbsent(direction, k -> new ArrayList<>())
                        .add(parts[0] + "->" + parts[1] + " x" + e.getValue());
            }
        }
        return out;
    }

    /** 支撑层反向依赖业务层的边（冻结基线 B3）。 */
    public static List<String> supportToBusinessEdges(List<JavaUnit> units) {
        Map<String, Integer> edges = packageEdges(units);
        List<String> out = new ArrayList<>();
        Set<String> business = Set.of("APP_SERVICE", "AI_ORCHESTRATION", "RETRIEVAL", "TOOL_ADAPTER", "API");
        for (Map.Entry<String, Integer> e : edges.entrySet()) {
            String[] parts = e.getKey().split(" -> ");
            Layer from = layerOf(parts[0]);
            Layer to = layerOf(parts[1]);
            if (from == null || to == null) {
                continue;
            }
            if (from == Layer.SUPPORT && business.contains(to.name())) {
                out.add(parts[0] + "->" + parts[1] + " x" + e.getValue());
            }
        }
        Collections.sort(out);
        return out;
    }

    /**
     * 包级环清单（冻结基线 B2）。
     *
     * <p>只报<b>最小互指对</b>（A→B 且 B→A），不报长环：长环数量随图密度组合爆炸，
     * 且对治理无增量信息；两两互指才是「谁离不开谁」的可执行结论。返回元素形如
     * {@code a<->b(出/入)}，按字母序稳定排列，便于逐轮对账。</p>
     */
    public static List<String> mutualPairs(List<JavaUnit> units) {
        Map<String, Integer> edges = packageEdges(units);
        Set<String> pairs = new LinkedHashSet<>();
        for (String key : edges.keySet()) {
            String[] parts = key.split(" -> ");
            String reverse = parts[1] + " -> " + parts[0];
            if (edges.containsKey(reverse) && parts[0].compareTo(parts[1]) < 0) {
                pairs.add(parts[0] + "<->" + parts[1] + "(" + edges.get(key) + "/" + edges.get(reverse) + ")");
            }
        }
        List<String> out = new ArrayList<>(pairs);
        out.sort(Comparator.naturalOrder());
        return out;
    }

    /** 按目标包聚合的入边数（用于「谁被依赖最多」的事实表）。 */
    public static Map<String, Integer> inEdgeCount(List<JavaUnit> units) {
        Map<String, Integer> edges = packageEdges(units);
        Map<String, Integer> in = new HashMap<>();
        for (String key : edges.keySet()) {
            String to = key.split(" -> ")[1];
            in.merge(to, 1, Integer::sum);
        }
        return in;
    }

    /** 第三方根包 → 引用文件数（冻结基线 B4）。 */
    public static Map<String, Integer> externalRootHits(List<JavaUnit> units) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (JavaUnit u : units) {
            for (String root : u.externalRoots()) {
                out.merge(root, 1, Integer::sum);
            }
        }
        return out;
    }

    /** 是否为 JDK 自带扩展命名空间（不计第三方）。 */
    public static boolean isJdkExtension(String rootPackage) {
        for (String jdk : JDK_EXTENSION_ROOTS) {
            if (rootPackage.equals(jdk) || rootPackage.startsWith(jdk + ".")) {
                return true;
            }
        }
        return false;
    }

    /** 测试库包根集合（只读）。 */
    public static Set<String> testOnlyRoots() {
        return TEST_ONLY_ROOTS;
    }

    /** 命中测试库包根的 import 清单（{@code 文件名 -> import}）。 */
    public static List<String> testOnlyImports(List<JavaUnit> units) {
        List<String> out = new ArrayList<>();
        for (JavaUnit u : units) {
            for (String root : u.externalRoots()) {
                for (String banned : TEST_ONLY_ROOTS) {
                    if (root.equals(banned) || root.startsWith(banned + ".")) {
                        out.add(u.fileName() + " -> " + root);
                    }
                }
            }
        }
        return out;
    }

    /**
     * 反向层边（冻结基线 B3）：源层 rank 大于目标层 rank 的包级边。
     *
     * <p>DRILL 不参与序（它是运行期外集合），互指与反向都单独成册。</p>
     */
    public static List<String> reverseRankEdges(List<JavaUnit> units) {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, Integer> e : packageEdges(units).entrySet()) {
            String[] parts = e.getKey().split(" -> ");
            Layer from = layerOf(parts[0]);
            Layer to = layerOf(parts[1]);
            if (from == null || to == null || from == Layer.DRILL || to == Layer.DRILL
                    || from == Layer.ENTRY) {
                continue;
            }
            if (from.rank() > to.rank()) {
                out.add(from.name() + "(" + from.rank() + ")->" + to.name() + "(" + to.rank()
                        + ") 边=" + parts[0] + "->" + parts[1] + " x" + e.getValue());
            }
        }
        out.sort(Comparator.naturalOrder());
        return out;
    }

    /** 指向某层的入边（{@code 源包 -> 目标包 x次数}），用于「演练包是否被运行期触达」判定。 */
    public static List<String> inboundTo(List<JavaUnit> units, Layer target) {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, Integer> e : packageEdges(units).entrySet()) {
            String[] parts = e.getKey().split(" -> ");
            Layer from = layerOf(parts[0]);
            Layer to = layerOf(parts[1]);
            if (to == target && from != null && from != target) {
                out.add(parts[0] + "->" + parts[1] + " x" + e.getValue());
            }
        }
        out.sort(Comparator.naturalOrder());
        return out;
    }

    /** 简易 DFS 可达性（供「e2e 是否被运行期链路触达」这类判定复用）。 */
    public static Set<String> reachable(String from, Map<String, List<String>> graph) {
        Set<String> seen = new LinkedHashSet<>();
        Deque<String> stack = new ArrayDeque<>();
        stack.push(from);
        while (!stack.isEmpty()) {
            String cur = stack.pop();
            if (!seen.add(cur)) {
                continue;
            }
            for (String next : graph.getOrDefault(cur, List.of())) {
                stack.push(next);
            }
        }
        return seen;
    }

    /** 出边邻接表（源包 → 目标包列表）。 */
    public static Map<String, List<String>> adjacency(List<JavaUnit> units) {
        Map<String, List<String>> graph = new HashMap<>();        for (String key : packageEdges(units).keySet()) {
            String[] parts = key.split(" -> ");
            graph.computeIfAbsent(parts[0], k -> new ArrayList<>()).add(parts[1]);
        }
        return graph;
    }

    /** 映射表构建（唯一真源；新增顶层包必须在此入册，否则 AB-01 直接红）。 */
    private static Map<String, Layer> buildMapping() {
        Map<String, Layer> m = new LinkedHashMap<>();
        m.put("controller", Layer.API);
        m.put("service", Layer.APP_SERVICE);
        m.put("conversation", Layer.APP_SERVICE);
        m.put("equipment", Layer.APP_SERVICE);
        m.put("two", Layer.APP_SERVICE);
        m.put("workflow", Layer.APP_SERVICE);
        m.put("rag", Layer.AI_ORCHESTRATION);
        m.put("prompt", Layer.AI_ORCHESTRATION);
        m.put("knowledge", Layer.RETRIEVAL);
        m.put("hybrid", Layer.RETRIEVAL);
        m.put("rerank", Layer.RETRIEVAL);
        m.put("tool", Layer.TOOL_ADAPTER);
        m.put("mcp", Layer.TOOL_ADAPTER);
        m.put("model", Layer.DOMAIN_DATA);
        m.put("dto", Layer.DOMAIN_DATA);
        m.put("history", Layer.DOMAIN_DATA);
        m.put("common", Layer.SUPPORT);
        m.put("config", Layer.SUPPORT);
        m.put("logging", Layer.SUPPORT);
        m.put("access", Layer.SUPPORT);
        m.put("observability", Layer.SUPPORT);
        // 上代-R1 观测指标面（OpsMetrics 门面/跨线程上下文/快照端点）——支撑层既有
        // 「可观测」语义位（logging/observability 同层），快照端点类走控制器角色坐标不入 API 层。
        m.put("ops", Layer.SUPPORT);
        // D80 限流与资源边界（滑动窗口+舱壁+入站过滤器）：横切支撑件，非业务编排
        m.put("ratelimit", Layer.SUPPORT);
        m.put("e2e", Layer.DRILL);
        m.put("experiment", Layer.DRILL);
        return Collections.unmodifiableMap(m);
    }
}
