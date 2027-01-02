package com.zl.d80.ops;

import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.Tag;
import io.micrometer.core.instrument.Tags;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 上代 观测指标门面（日志、指标、Trace 与 Token 统计迭代新增）。
 *
 * <p><b>为什么是静态门面而不是 Spring Bean</b>：挂点分布在静态工具类
 * （{@code ModelCallRecorder}）与非容器装配产物（Hybrid 手动 new 链、MCP stdio 进程内
 * handler）上，Bean 注入会把指标面绑死在容器装配顺序上并逼出第二套通道；
 * 与 {@code ModelCallRecorder} 的静态单例取向保持同形制。</p>
 *
 * <p><b>依赖口径</b>：micrometer-core 1.15.x 已由 Spring Boot 传递进入 compile 树
 * （留痕 docs/../dtree-micrometer.txt），<b>零新增 pom 依赖</b>；
 * 未引入 actuator / prometheus exporter——任务书口径为"按当前指标可用性采集"，
 * 本类即当前可用性边界内的指标权威源。</p>
 *
 * <p><b>不伪造纪律</b>：token 计数只在 Provider usage 真实存在（AVAILABLE/PARTIAL）
 * 时进入 {@link #M_MODEL_TOKENS}；NOT_RETURNED/NOT_SUPPORTED 走
 * {@link #M_MODEL_USAGE_ABSENT} 计数，绝不落 0 值 token。</p>
 *
 * <p><b>标签纪律</b>：tag 值只允许机读枚举名/白名单名，禁止自由文本与敏感值——
 * {@link #sanitizeTagValue} 兜底截断并剔除控制字符（防误把查询原文写进指标标签）。</p>
 *
 * @author 项目迭代（上代-R1：日志、指标、Trace 与 Token 统计）
 */
public final class OpsMetrics {

    // ==== 指标名常量（与 METRIC_DEFINITIONS 一一对应，测试双向对账） ====

    /** API 请求计数（Controller 访问切面挂点）。 */
    public static final String M_API_CALLS = "d80.api.calls";
    /** API 方法级耗时。 */
    public static final String M_API_DURATION = "d80.api.duration";
    /** RAG 问答终态计数（七态，RagOrchestrator 壳形挂点）。 */
    public static final String M_RAG_ANSWERS = "d80.rag.answers";
    /** RAG 问答端到端耗时。 */
    public static final String M_RAG_DURATION = "d80.rag.duration";
    /** 混合检索调用计数（成功/失败与失败细分码）。 */
    public static final String M_SEARCH_CALLS = "d80.search.calls";
    /** 检索执行耗时。 */
    public static final String M_SEARCH_DURATION = "d80.search.duration";
    /** 模型调用计数（SUCCESS/ERROR/CANCELLED × SYNC/STREAM）。 */
    public static final String M_MODEL_CALLS = "d80.model.calls";
    /** 模型调用耗时。 */
    public static final String M_MODEL_DURATION = "d80.model.duration";
    /** 真实 usage 的 token 计数（仅 AVAILABLE/PARTIAL 时增长）。 */
    public static final String M_MODEL_TOKENS = "d80.model.tokens";
    /** Provider 未返回/不支持 usage 的次数（不伪造声明位）。 */
    public static final String M_MODEL_USAGE_ABSENT = "d80.model.usage.absent";
    /** 工具调用计数（台账终态挂点）。 */
    public static final String M_TOOL_CALLS = "d80.tool.calls";
    /** 工具执行耗时。 */
    public static final String M_TOOL_DURATION = "d80.tool.duration";
    /** MCP 工具入口计数（桥接轴，跨进程不可传递 requestId 时如实记 UNTRACKED）。 */
    public static final String M_MCP_CALLS = "d80.mcp.calls";
    /** 降级/回退发生计数（触发臂细分）。 */
    public static final String M_DEGRADATIONS = "d80.degradations";
    /** Workflow 引擎终局计数（verdict 细分）。 */
    public static final String M_WORKFLOW_RUNS = "d80.workflow.runs";
    /**
     * 低基数治理拒收计数（上代-R2 整改④）：tag 值越出封闭词表或机读形状时归
     * {@link #OTHER_BUCKET} 并在此计数——<b>越界事件本身可观测</b>，自由文本
     * （用户输入/动态错误消息）绝不成为标签。
     */
    public static final String M_TAG_REJECTED = "d80.metrics.tag_rejected";

    /**
     * D80 限流与资源边界决策计数：axes=layer（api|model|sse 封闭词表）、
     * decision（allow|reject|overflow 封闭词表）——被拒与放行都可观测，
     * 溢出（登记表洪泛自保放行）单列轴值防止误读成正常放行。
     */
    public static final String M_RATE_DECISIONS = "d80.ratelimit.decisions";

    /** 指标定义（指标定义表的机器可读权威源，快照端点原样输出）。 */
    public record MetricDef(String name, String kind, String axes, String meaning) {
    }

    /** 指标定义表：任何新增写点必须同步入册（OBS2 族有双向对账断言）。 */
    public static final List<MetricDef> METRIC_DEFINITIONS = List.of(
            new MetricDef(M_API_CALLS, "counter", "controller,outcome",
                    "Controller 方法级请求数；outcome=ok|error（异常路径同样计数=失败必可观测）"),
            new MetricDef(M_API_DURATION, "timer", "controller,outcome",
                    "Controller 方法级耗时（切面计时，隔离序列化开销）"),
            new MetricDef(M_RAG_ANSWERS, "counter", "status,mocked",
                    "RAG 问答终态计数（SUCCESS/RETRIEVAL_FAILED/NO_HIT/CLARIFY_REQUIRED/"
                            + "EVIDENCE_CONFLICT/NO_USABLE_CONTEXT/GENERATION_FAILED 七态）"),
            new MetricDef(M_RAG_DURATION, "timer", "status",
                    "RAG 问答端到端耗时（含检索、评估、组装、生成、校验全链）"),
            new MetricDef(M_SEARCH_CALLS, "counter", "outcome,reason",
                    "混合检索调用计数；失败细分 reason=异常细分码（机读），向量臂/关键词臂"
                            + "内部失败均在此收口并同步 d80.degradations"),
            new MetricDef(M_SEARCH_DURATION, "timer", "outcome",
                    "混合检索耗时（双路+RRF 全程）"),
            new MetricDef(M_MODEL_CALLS, "counter", "status,mode",
                    "逻辑模型调用计数（SUCCESS/ERROR/CANCELLED × SYNC/STREAM），"
                            + "与 MODEL_CALL JSON 日志同源同终态"),
            new MetricDef(M_MODEL_DURATION, "timer", "status",
                    "模型调用耗时（start→finish，含流式全程）"),
            new MetricDef(M_MODEL_TOKENS, "counter", "type,usageStatus",
                    "token 累计（type=prompt|completion|total）；<b>仅 Provider 真实返回时增长</b>，"
                            + "NOT_RETURNED/NOT_SUPPORTED 不产生任何 token 数值"),
            new MetricDef(M_MODEL_USAGE_ABSENT, "counter", "usageStatus",
                    "usage 缺失计数（NOT_RETURNED|NOT_SUPPORTED）——不伪造 token 的机读声明位"),
            new MetricDef(M_TOOL_CALLS, "counter", "tool,status",
                    "工具调用计数；status=台账终态（与权威 21 列台账同一收口点）"),
            new MetricDef(M_TOOL_DURATION, "timer", "tool,status",
                    "工具执行耗时（预算/重试之后的净执行口径以台账 elapsed 为准）"),
            new MetricDef(M_MCP_CALLS, "counter", "tool,status,traceBridged",
                    "MCP 工具 handler 入口计数；traceBridged=yes|no（R2 整改③：业务 TraceId "
                            + "经 HTTP 请求头进 transportContext 并在 handler 线程恢复 MDC，"
                            + "no=桥接键缺失的如实申报，不伪造传递）"),
            new MetricDef(M_DEGRADATIONS, "counter", "arm",
                    "降级/回退计数；arm=触发臂（KEYWORD_SEARCH_FAILED/VECTOR_INDEX_FAILED/"
                            + "RERANK_FALLBACK_LOCAL 等机读键，与 DegradationCatalog 词汇对齐）"),
            new MetricDef(M_WORKFLOW_RUNS, "counter", "verdict",
                    "Workflow 引擎终局计数（九态 verdict；引擎不变量违例以异常上抛，"
                            + "在 API 层 outcome=error 兜底可见）"),
            new MetricDef(M_TAG_REJECTED, "counter", "metric,axis",
                    "低基数治理拒收计数（R2 整改④）：tag 值越出封闭词表或机读形状时被归入 "
                            + "__other__ ——越界事件可观测，自由文本绝不入标签基数"),
            new MetricDef(M_RATE_DECISIONS, "counter", "layer,decision",
                    "D80 限流决策计数：layer=api|model|sse；decision=allow|reject|overflow"
                            + "（overflow=登记表洪泛自保放行，拒绝路径必计=资源边界事件可还原）"));

    // ==== 低基数治理（上代-R2 整改④）====

    /**
     * 轴封闭词表：轴名 → 合法值集。装配期经 {@link #registerVocabulary} 登记
     * （tool 轴=在册工具名+兜底桶）；命中直放，越界归 {@link #OTHER_BUCKET}
     * 并计 {@link #M_TAG_REJECTED}。无词表的轴走机读形状判定（{@link #MACHINE_READABLE}）。
     */
    private static final Map<String, java.util.Set<String>> AXIS_VOCABULARIES =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** 越界值统一兜底桶（单值低基数，可告警聚合）。 */
    public static final String OTHER_BUCKET = "__other__";

    /**
     * 机读形状（无词表轴的合格线）：字母数字下划线点井号连字符，1~64，
     * 无空白/换行/控制字符——用户输入与自然语言错误文本必然越界。
     */
    private static final java.util.regex.Pattern MACHINE_READABLE =
            java.util.regex.Pattern.compile("[A-Za-z0-9_#.\\-]{1,64}");

    /** 登记轴封闭词表（重复登记取并集；装配方调用，运行期只读判定）。 */
    public static void registerVocabulary(String axis, java.util.Collection<String> values) {
        if (axis == null || axis.isBlank() || values == null || values.isEmpty()) {
            return;
        }
        AXIS_VOCABULARIES.computeIfAbsent(axis,
                k -> java.util.concurrent.ConcurrentHashMap.newKeySet()).addAll(values);
    }

    /** 只读：已登记词表的轴名集（守卫/测试用）。 */
    public static java.util.Set<String> vocabularyAxes() {
        return java.util.Set.copyOf(AXIS_VOCABULARIES.keySet());
    }

    /**
     * 轴值治理（写路径唯一闸口，toTags 调用）：封闭词表优先，未登记轴走机读形状；
     * 越界归兜底桶并计数——拒绝不静默，原事件计数不丢（同指标以桶值落账）。
     */
    private static String resolveAxisValue(String axis, String rawValue, String metricName) {
        String value = sanitizeTagValue(rawValue);
        java.util.Set<String> vocabulary = AXIS_VOCABULARIES.get(axis);
        boolean accepted = vocabulary != null
                ? vocabulary.contains(value)
                : MACHINE_READABLE.matcher(value).matches();
        if (accepted) {
            return value;
        }
        REGISTRY.counter(M_TAG_REJECTED, Tags.of(Tag.of("metric", sanitizeTagValue(metricName)),
                Tag.of("axis", sanitizeTagValue(axis)))).increment();
        return OTHER_BUCKET;
    }

    private static final SimpleMeterRegistry REGISTRY = new SimpleMeterRegistry();

    /** tag 值长度上限（防长文本入标签造成基数爆炸与敏感滞留）。 */
    static final int TAG_VALUE_MAX_LEN = 64;

    private OpsMetrics() {
    }

    /** 只读访问底层注册表（测试断言用；生产代码走门面方法）。 */
    public static SimpleMeterRegistry registry() {
        return REGISTRY;
    }

    /** 计数 +1。tags 必须是 key,value 成对的机读值（越界值经轴治理归 __other__）。 */
    public static void count(String name, String... tags) {
        REGISTRY.counter(name, toTags(name, tags)).increment();
    }

    /** 计数 +n（token 累计用；负值静默拒绝，绝不制造假量）。 */
    public static void add(String name, long n, String... tags) {
        if (n < 0) {
            return;
        }
        REGISTRY.counter(name, toTags(name, tags)).increment(n);
    }

    /** 记录耗时（毫秒；负值钳 0）。 */
    public static void time(String name, long millis, String... tags) {
        REGISTRY.timer(name, toTags(name, tags)).record(Duration.ofMillis(Math.max(0, millis)));
    }

    /**
     * 指标快照（观测查询样例的数据源）：按名称前缀过滤，输出机读排序列表。
     *
     * @param prefix 名称前缀；null/空 = 全量
     */
    public static List<Map<String, Object>> snapshot(String prefix) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Meter meter : REGISTRY.getMeters()) {
            String name = meter.getId().getName();
            if (prefix != null && !prefix.isBlank() && !name.startsWith(prefix)) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("name", name);
            row.put("kind", meter.getId().getType().name());
            Map<String, String> tags = new TreeMap<>();
            for (Tag tag : meter.getId().getTags()) {
                tags.put(tag.getKey(), tag.getValue());
            }
            row.put("tags", tags);
            for (io.micrometer.core.instrument.Measurement m : meter.measure()) {
                row.put(m.getStatistic().name().toLowerCase(), round(m.getValue()));
            }
            out.add(row);
        }
        out.sort(Comparator.comparing((Map<String, Object> r) -> String.valueOf(r.get("name")))
                .thenComparing(r -> String.valueOf(r.get("tags"))));
        return List.copyOf(out);
    }

    /** tag 值消毒：null→"NONE"，控制字符剔除，长度截断（兜底纪律，见类注释）。 */
    static String sanitizeTagValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return "NONE";
        }
        StringBuilder sb = new StringBuilder(Math.min(raw.length(), TAG_VALUE_MAX_LEN));
        for (int i = 0; i < raw.length() && sb.length() < TAG_VALUE_MAX_LEN; i++) {
            char c = raw.charAt(i);
            if (!Character.isISOControl(c)) {
                sb.append(c);
            }
        }
        return sb.isEmpty() ? "NONE" : sb.toString();
    }

    private static Tags toTags(String metricName, String... tags) {
        if (tags == null || tags.length == 0) {
            return Tags.empty();
        }
        if (tags.length % 2 != 0) {
            // 调用方组错即编程缺陷：显式失败，不静默丢尾（静默会让指标口径悄悄变形）
            throw new IllegalArgumentException("OPS_TAGS_UNBALANCED: tags 必须成对");
        }
        List<Tag> list = new ArrayList<>(tags.length / 2);
        for (int i = 0; i < tags.length; i += 2) {
            String axis = sanitizeTagValue(tags[i]);
            list.add(Tag.of(axis, resolveAxisValue(axis, tags[i + 1], metricName)));
        }
        return Tags.of(list);
    }

    private static double round(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) {
            return 0d;
        }
        return Math.round(v * 1000d) / 1000d;
    }
}
