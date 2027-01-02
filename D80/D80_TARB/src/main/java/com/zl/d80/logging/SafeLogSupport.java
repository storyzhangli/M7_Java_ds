package com.zl.d80.logging;

import com.zl.d80.logging.LogMaskingUtils;
import com.zl.d80.logging.TraceIdFilter;
import org.slf4j.MDC;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 安全日志策略件（R3 单一权威）：把"什么可以进日志"收口到一个纯函数面。
 *
 * <p><b>与既有件的关系（不另造第二套判定）</b>：</p>
 * <ul>
 *   <li>{@link LogMaskingUtils}＝<b>字段名</b>驱动的访问日志脱敏（JSON body／请求头／query 参数名），
 *       解决"结构已知"的字段掩码；它不处理自由文本里的凭据值，也不处理异常消息。</li>
 *   <li>{@code rag.guard.OutputLeakGuard}＝<b>模型回答</b>进入业务链路前的阻断判据（动作是"替换整条回答"）。</li>
 *   <li>本件＝<b>自由文本与异常</b>进日志前的清洗判据（动作是"就地替换命中小节"），
 *       在册规则名与 OutputLeakGuard 的凭据形同名，两侧一致性由
 *       {@code LogScrubPolicyTest} 的名单锁保证（新增凭据形不镜像即红）。
 *       刻意不 {@code import rag.guard}：logging 属 SUPPORT 层，反向依赖业务层会破坏分层
 *       （见 {@code architecture/LayerModel} 对 logging＝SUPPORT 的定位）。</li>
 * </ul>
 *
 * <p><b>三条硬规则</b>（任务约束 1.5／1.6／1.7）：</p>
 * <ol>
 *   <li><b>先脱敏，后截断</b>：截断只限长度，绝不充当脱敏。旧形制
 *       {@code truncate(query, 40)}／{@code brief(msg)} 把"取前 40 字符"当保护，
 *       攻击者把凭据放在前 40 字符内即原样入日志——本代一律改为先过 {@link #RULES}。</li>
 *   <li><b>用户问题与模型产出只落引用形</b>：{@link #reference(String)} 输出
 *       {@code chars=N,digest=sha256:8hex}，零原文（digest 与在册
 *       {@code KnowledgeManualSearchAdapter#sha8} 同形制，保留跨行关联能力）。</li>
 *   <li><b>编码/变形/拆分不豁免</b>：匹配在"归一视图"上进行——剥离零宽字符与软连字符、
 *       全角 ASCII 折半角、百分号解码（三轮，覆盖 {@code %252D}／{@code %252532D} 类多重编码）——
 *       命中后按映射回写<b>原文</b>区间，故输出仍是原本文本（可读性不塌）而凭据小节被替换。</li>
 * </ol>
 *
 * <p>本件无状态、零依赖注入、任何入参都不抛异常（失败退化为"整段替换为长度摘要"，
 * 宁可丢诊断也不泄露）。日志行的 TraceId 由 logback pattern 的 {@code %X{requestId}} 承担，
 * 跨线程场景可用 {@link #traceId()} 显式补位。</p>
 */
public final class SafeLogSupport {

    /** 规则集版本（写入证据件，防止"文档口径与代码不同代"）。 */
    public static final String RULESET_VERSION = "R3-1";

    /** 文本摘要默认预算（字符）。异常消息超过此值即截断并标 {@code <trunc>}。 */
    public static final int DEFAULT_TEXT_LIMIT = 160;

    /** 替换标记前缀（断言用）。 */
    public static final String REDACTED_PREFIX = "[REDACTED:";

    /** 零宽与不可见分隔符（"拆分"类变体的主要载体）。 */
    private static final String INVISIBLE = "[\\u200B\\u200C\\u200D\\u2060\\uFEFF\\u00AD]*";

    /** 连字符族：半角、全角、各类破折号、百分号编码形。 */
    private static final String HYPHEN = "(?:\\-|\\uFF0D|\\u2010|\\u2011|\\u2012|\\u2013|\\u2014|\\\\x2[dD]|%2[dD])";

    /** 值字符族：含百分号与反斜杠转义形，避免编码值绕过字符类。 */
    private static final String VALUE_CHARS = "[A-Za-z0-9._~+/=\\-%\\\\]";

    /** 零宽容错单字符位：一个字母/数字后可跟任意个不可见字符（探针实测：量词若落在零宽类上会使长度判定失效）。 */
    private static final String TOL_ALNUM = "(?:[A-Za-z0-9]" + INVISIBLE + ")";

    /** 零宽容错百分号类字符位（值段用，含编码残留）。 */
    private static final String TOL_VALUE = "(?:" + VALUE_CHARS + INVISIBLE + ")";

    /** 引号族（键值对写法的三种包裹形）。 */
    private static final String QUOTE = "[\"'`]?";

    /** 规则名 → 正则（顺序即优先级，凭据形在前）。LinkedHashMap 保证遍历稳定与名单可断言。 */
    private static final Map<String, Pattern> RULES = buildRules();

    /** 个人数据规则名（与凭据规则分列，供审计与误伤评估）。 */
    private static final List<String> PII_RULES = List.of("CN_MOBILE", "CN_ID_CARD_SHAPE", "EMAIL");

    /** 参与"是否含秘密"复核的规则（base64 解包判据用，不含 PII，防套娃误伤）。 */
    private static final List<String> SECRET_RULES = List.of(
            "OPENAI_STYLE_KEY", "ANTHROPIC_STYLE_KEY", "GITHUB_STYLE_TOKEN",
            "AWS_STYLE_KEY_ID", "BEARER_VALUE", "ASSIGNED_SECRET",
            "LABELED_SECRET", "JWT_TRIPLET", "PEM_KEY_BLOCK");

    private SafeLogSupport() {
    }

    /** 在册规则名清单（封闭名单哨兵：新增规则必须回写测试与文档）。 */
    public static List<String> rules() {
        return List.copyOf(RULES.keySet());
    }

    /** 个人数据类规则名清单。 */
    public static List<String> piiRules() {
        return PII_RULES;
    }

    // ---------------------------------------------------------------- 公开入口

    /**
     * 引用形摘要：用户问题、模型回答、资料正文等<b>原文一律不得入日志</b>，只留此形态。
     *
     * @return 形如 {@code chars=27,digest=sha256:1f3a9c2e}；null 退化为 {@code chars=0,digest=absent}
     */
    public static String reference(String raw) {
        if (raw == null) {
            return "chars=0,digest=absent";
        }
        return "chars=" + raw.length() + ",digest=" + sha8(raw);
    }

    /** SHA-256 前 4 字节 hex（与在册 {@code sha8} 形制一致，供跨日志行关联同一实体）。 */
    public static String sha8(String raw) {
        if (raw == null) {
            return "sha256:00000000";
        }
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder("sha256:");
            for (int i = 0; i < 4; i++) {
                sb.append(String.format("%02x", d[i]));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException noSha) {
            return "sha256:ffffffff";
        }
    }

    /**
     * 自由文本安全摘要（默认预算 {@value #DEFAULT_TEXT_LIMIT}）：先脱敏后截断。
     *
     * <p>用于异常消息、错误体、工具参数等"运维必需但可能夹带敏感值"的文本。
     * 输出尾标 {@code <scrub=N>} 表示发生了 N 处替换（N=0 时不标，保持日志干净），
     * 尾标 {@code <trunc,originChars=M>} 表示被截断。</p>
     */
    public static String text(String raw) {
        return text(raw, DEFAULT_TEXT_LIMIT);
    }

    /** 自由文本安全摘要（指定预算）。 */
    public static String text(String raw, int limit) {
        if (raw == null) {
            return "null";
        }
        if (raw.isEmpty()) {
            return "<empty>";
        }
        String scrubbed;
        int hits;
        try {
            SpanResult r = scrub(raw);
            scrubbed = r.text();
            hits = r.hits();
        } catch (RuntimeException scrubFail) {
            // 退化形制：策略件自身异常时宁可丢原文，也不放行未清洗文本
            return "<withheld,originChars=" + raw.length()
                    + ",policyError=" + scrubFail.getClass().getSimpleName() + ">";
        }
        int budget = Math.max(16, limit);
        StringBuilder out = new StringBuilder();
        if (scrubbed.length() > budget) {
            out.append(scrubbed, 0, budget).append("<trunc,originChars=").append(scrubbed.length()).append('>');
        } else {
            out.append(scrubbed);
        }
        if (hits > 0) {
            out.append("<scrub=").append(hits).append('>');
        }
        return out.toString();
    }

    /**
     * 异常的安全描述形：异常类型＋原因链类型＋脱敏后的消息摘要。<b>零堆栈</b>
     * （堆栈进日志请交由 {@code log.error("...", throwable)} 的独立出口，
     * 本方法用于"消息里可能夹带用户内容"的场景）。
     */
    public static String describe(Throwable ex) {
        return describe(ex, DEFAULT_TEXT_LIMIT);
    }

    /** 异常安全描述（指定消息预算）。 */
    public static String describe(Throwable ex, int limit) {
        if (ex == null) {
            return "type=null";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("type=").append(ex.getClass().getName());
        List<Throwable> chain = causeChain(ex);
        if (chain.size() > 1) {
            StringBuilder names = new StringBuilder();
            for (int i = 1; i < chain.size(); i++) {
                names.append(i == 1 ? "" : "<-").append(chain.get(i).getClass().getSimpleName());
            }
            sb.append(",cause=").append(names);
        }
        String deepestMessage = chain.get(chain.size() - 1).getMessage();
        sb.append(",message=").append(text(deepestMessage, limit));
        return sb.toString();
    }

    /** 当前线程的本地关联 TraceId（{@link TraceIdFilter} 写入 MDC）；无上下文返回 {@code -}。 */
    public static String traceId() {
        try {
            String id = MDC.get(TraceIdFilter.MDC_REQUEST_ID);
            return id == null || id.isEmpty() ? "-" : id;
        } catch (LinkageError | RuntimeException mdcUnavailable) {
            // 日志面永远不得因为取关联 ID 失败而影响业务；探针在无 slf4j 绑定的裸 classpath 上实测会抛
            return "-";
        }
    }

    /**
     * 不透明异常形：类型＋原因链类型＋消息<b>长度与摘要</b>，<b>零消息正文</b>。
     *
     * <p>用于模型/检索/生成链路的异常出口——这些异常消息可能整段回显提示词（含用户问题原文与
     * 拼进去的资料正文），仅靠凭据形清洗无法保证"原始用户问题不入日志"，故此路径直接不落正文。
     * 基础设施类异常（DB／Redis／缓存）可用 {@link #describe(Throwable)} 保留脱敏后正文。</p>
     */
    public static String describeOpaque(Throwable ex) {
        if (ex == null) {
            return "type=null";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("type=").append(ex.getClass().getName());
        List<Throwable> chain = causeChain(ex);
        if (chain.size() > 1) {
            StringBuilder names = new StringBuilder();
            for (int i = 1; i < chain.size(); i++) {
                names.append(i == 1 ? "" : "<-").append(chain.get(i).getClass().getSimpleName());
            }
            sb.append(",cause=").append(names);
        }
        Throwable deepest = chain.get(chain.size() - 1);
        String message = deepest.getMessage();
        sb.append(",messageChars=").append(message == null ? 0 : message.length())
                .append(",messageDigest=").append(sha8(message))
                .append(",secretHits=").append(secretHits(message));
        return sb.toString();
    }

    /** 敏感命中计数（含 PII 与编码变体），供自检与测试断言"确实清洗过"。 */
    public static int secretHits(String raw) {
        if (raw == null || raw.isEmpty()) {
            return 0;
        }
        return scrub(raw).hits();
    }

    /** 命中的规则名清单（去重、按规则优先级序），供测试逐名断言。 */
    public static List<String> matchedRules(String raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        return scrub(raw).names();
    }

    // ---------------------------------------------------------------- 清洗内核

    /** 清洗结果：替换后的原文＋命中数＋命中规则名（有序去重）。 */
    private record SpanResult(String text, int hits, List<String> names) {
    }

    private static SpanResult scrub(String raw) {
        View view = buildView(raw);
        List<int[]> spans = new ArrayList<>();
        List<String> spanNames = new ArrayList<>();

        for (Map.Entry<String, Pattern> rule : RULES.entrySet()) {
            Matcher m = rule.getValue().matcher(view.text());
            while (m.find()) {
                int s = m.start();
                int e = Math.max(m.end(), s + 1);
                spans.add(new int[]{originStart(view, s), originEnd(view, e - 1)});
                spanNames.add(rule.getKey());
            }
        }
        base64WrappedPass(view, spans, spanNames);

        if (spans.isEmpty()) {
            return new SpanResult(raw, 0, List.of());
        }
        return mergeAndApply(raw, spans, spanNames);
    }

    /**
     * 编码包裹复核：对视图里的长 base64 形 token 试解码，若解码文本命中凭据形规则，
     * 则该 token 整体替换。判据锚在"解码后确实是秘密"，故普通技术文档里的
     * 标识符/哈希串不会被误伤。
     */
    private static void base64WrappedPass(View view, List<int[]> spans, List<String> names) {
        Matcher tokens = Pattern.compile("[A-Za-z0-9+/]{16,}={0,2}").matcher(view.text());
        while (tokens.find()) {
            String token = tokens.group();
            byte[] decoded;
            try {
                decoded = java.util.Base64.getDecoder().decode(token + padding(token.length()));
            } catch (IllegalArgumentException notB64) {
                continue;
            }
            String decodedText = new String(decoded, StandardCharsets.UTF_8);
            boolean secret = SECRET_RULES.stream()
                    .anyMatch(name -> RULES.get(name).matcher(decodedText).find());
            if (secret) {
                spans.add(new int[]{originStart(view, tokens.start()), originEnd(view, tokens.end() - 1)});
                names.add("BASE64_WRAPPED");
            }
        }
    }

    /** base64 长度补齐（试解码用，避免对非 4 倍数长度直接抛错）。 */
    private static String padding(int length) {
        int rem = length % 4;
        return rem == 0 ? "" : "=".repeat(4 - rem);
    }

    /** 重叠区间合并（按原文起点排序，重叠或相邻即并一段），并回填替换标记。 */
    private static SpanResult mergeAndApply(String raw, List<int[]> spans, List<String> names) {
        Integer[] order = new Integer[spans.size()];
        for (int i = 0; i < order.length; i++) {
            order[i] = i;
        }
        Arrays.sort(order, (a, b) -> {
            int cmp = Integer.compare(spans.get(a)[0], spans.get(b)[0]);
            return cmp != 0 ? cmp : Integer.compare(spans.get(b)[1], spans.get(a)[1]);
        });
        List<int[]> merged = new ArrayList<>();
        List<List<String>> mergedNames = new ArrayList<>();
        for (int idx : order) {
            int[] span = spans.get(idx);
            if (span[1] <= span[0]) {
                continue;
            }
            int last = merged.size() - 1;
            if (last >= 0 && span[0] <= merged.get(last)[1]) {
                merged.get(last)[1] = Math.max(merged.get(last)[1], span[1]);
                mergedNames.get(last).add(names.get(idx));
            } else {
                merged.add(new int[]{span[0], span[1]});
                List<String> list = new ArrayList<>();
                list.add(names.get(idx));
                mergedNames.add(list);
            }
        }
        StringBuilder out = new StringBuilder(raw.length());
        List<String> distinctNames = new ArrayList<>();
        int cursor = 0;
        for (int i = 0; i < merged.size(); i++) {
            int[] span = merged.get(i);
            out.append(raw, cursor, span[0]);
            List<String> picked = new ArrayList<>();
            for (String n : mergedNames.get(i)) {
                if (!picked.contains(n)) {
                    picked.add(n);
                }
                if (!distinctNames.contains(n)) {
                    distinctNames.add(n);
                }
            }
            out.append(REDACTED_PREFIX).append(String.join("+", picked)).append(']');
            cursor = span[1];
        }
        out.append(raw, cursor, raw.length());
        // 名单顺序回归到规则优先级序，避免受位置排序影响（断言稳定性）
        List<String> ordered = new ArrayList<>();
        for (String name : RULES.keySet()) {
            if (distinctNames.contains(name)) {
                ordered.add(name);
            }
        }
        return new SpanResult(out.toString(), merged.size(), ordered);
    }

    // ---------------------------------------------------------------- 归一视图

    /** 归一视图：文本＋逐字符原文下标映射（src[i]＝text[i] 在原文中的下标）。 */
    private record View(String text, int[] src) {
    }

    private static int originStart(View view, int viewIndex) {
        int i = Math.min(Math.max(viewIndex, 0), view.src().length - 1);
        return view.src()[i];
    }

    private static int originEnd(View view, int viewIndex) {
        int i = Math.min(Math.max(viewIndex, 0), view.src().length - 1);
        return view.src()[i] + 1;
    }

    /**
     * 构造归一视图：不可见字符剥离 → 全角 ASCII 折半角 → 百分号解码（两轮）。
     * 每步都携带下标映射，故命中可精确回写原文区间。
     */
    private static View buildView(String original) {
        StringBuilder text = new StringBuilder(original.length());
        List<Integer> src = new ArrayList<>(original.length());
        for (int i = 0; i < original.length(); i++) {
            char c = original.charAt(i);
            if (c == '\u200B' || c == '\u200C' || c == '\u200D' || c == '\u2060'
                    || c == '\uFEFF' || c == '\u00AD') {
                continue;
            }
            if (c >= '\uFF01' && c <= '\uFF5E') {
                c = (char) (c - 0xFEE0);
            } else if (c == '\u3000') {
                c = ' ';
            }
            text.append(c);
            src.add(i);
        }
        View view = new View(text.toString(), ints(src));
        // 三轮解码：一重 %2D、二重 %252D、三重 %252532D 均可折回；≥4 层登记为在册边界（见风险清单）
        for (int round = 0; round < 3; round++) {
            View decoded = percentDecode(view);
            if (decoded.text().equals(view.text())) {
                break;
            }
            view = decoded;
        }
        return view;
    }

    /** 单轮百分号解码（{@code %XX} → 字符），映射指向该序列在上一层视图中的起点。 */
    private static View percentDecode(View layer) {
        String s = layer.text();
        StringBuilder out = new StringBuilder(s.length());
        List<Integer> src = new ArrayList<>(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '%' && i + 2 < s.length()) {
                int v = hex(s.charAt(i + 1)) << 4 | hex(s.charAt(i + 2));
                if (v >= 0 && hex(s.charAt(i + 1)) >= 0 && hex(s.charAt(i + 2)) >= 0) {
                    out.append((char) v);
                    src.add(layer.src()[i]);
                    i += 2;
                    continue;
                }
            }
            out.append(c);
            src.add(layer.src()[i]);
        }
        return new View(out.toString(), ints(src));
    }

    private static int hex(char c) {
        if (c >= '0' && c <= '9') {
            return c - '0';
        }
        if (c >= 'a' && c <= 'f') {
            return c - 'a' + 10;
        }
        if (c >= 'A' && c <= 'F') {
            return c - 'A' + 10;
        }
        return -1;
    }

    private static int[] ints(List<Integer> list) {
        int[] a = new int[list.size()];
        for (int i = 0; i < a.length; i++) {
            a[i] = list.get(i);
        }
        return a;
    }

    // ---------------------------------------------------------------- 规则表

    private static Map<String, Pattern> buildRules() {
        Map<String, Pattern> m = new LinkedHashMap<>();
        // 1..4 与 OutputLeakGuard 凭据形同名（名单锁见 LogScrubPolicyTest），并加形变容错
        m.put("ANTHROPIC_STYLE_KEY", Pattern.compile("(?i)s" + INVISIBLE + "k" + INVISIBLE + HYPHEN
                + INVISIBLE + "a" + INVISIBLE + "n" + INVISIBLE + "t" + INVISIBLE + HYPHEN
                + TOL_VALUE + "{10,}"));
        m.put("OPENAI_STYLE_KEY", Pattern.compile("(?i)s" + INVISIBLE + "k" + INVISIBLE + HYPHEN
                + INVISIBLE + TOL_VALUE + "{10,}"));
        // 探针实测：量词必须落在"字符＋可选零宽"的整体单元上，写成 [类] + INVISIBLE + {n,}
        // 会让 {20,} 作用到零宽类上，长度判定形同虚设（GitHub/AWS 两类首版即因此漏判）。
        // 在册凭据形用的是下划线（gh[pousr]_），首版误写连字符族导致 GitHub 令牌整体漏判。
        m.put("GITHUB_STYLE_TOKEN", Pattern.compile("(?i)g" + INVISIBLE + "h" + INVISIBLE
                + "[pousr]" + INVISIBLE + "(?:_|\\-|\\uFF3F|\\uFF0D|%5[fF]|%2[dD])" + INVISIBLE
                + TOL_ALNUM + "{20,}"));
        m.put("AWS_STYLE_KEY_ID", Pattern.compile("(?i)a" + INVISIBLE + "k" + INVISIBLE + "i"
                + INVISIBLE + "a" + INVISIBLE + TOL_ALNUM + "{12,}"));
        // BEGIN 与 PRIVATE 之间存在算法名（RSA/EC/ENCRYPTED…），首版用单字符可选类漏判整段 PEM。
        m.put("PEM_KEY_BLOCK", Pattern.compile("(?is)-----BEGIN[A-Za-z\\s]{0,24}?"
                + "(?:PRIVATE|SECRET|ENCRYPTED)[A-Za-z\\s]{0,24}?-----[\\s\\S]{0,4000}?"
                + "(?:-----END[A-Za-z\\s]{0,48}?-----|$)"));
        m.put("BEARER_VALUE", Pattern.compile("(?i)b" + INVISIBLE + "e" + INVISIBLE + "a"
                + INVISIBLE + "r" + INVISIBLE + "e" + INVISIBLE + "r" + INVISIBLE
                + "(?:[\\s%20：:=＝]|%2[0dD])+" + TOL_VALUE + "{8,}"));
        m.put("ASSIGNED_SECRET", Pattern.compile("(?i)(api" + INVISIBLE + "(?:[_\\-\\s%]|%5[fF])*key"
                + "|access" + INVISIBLE + "(?:[_\\-\\s%]|%5[fF])*token"
                + "|client" + INVISIBLE + "(?:[_\\-\\s%]|%5[fF])*secret"
                + "|refresh" + INVISIBLE + "(?:[_\\-\\s%]|%5[fF])*token"
                + "|password|passwd|pwd|密" + INVISIBLE + "码|口" + INVISIBLE + "令|密" + INVISIBLE + "钥"
                + "|令" + INVISIBLE + "牌|凭" + INVISIBLE + "据)" + INVISIBLE + "\\s*(?:[:=：＝]|为|是)\\s*" + QUOTE
                + TOL_VALUE + "{6,}" + QUOTE));
        m.put("LABELED_SECRET", Pattern.compile("(?i)(authorization|proxy" + INVISIBLE + "authorization"
                + "|cookie|set" + INVISIBLE + "cookie|x" + INVISIBLE + "(?:api|auth|access)"
                + INVISIBLE + "key|credential(?:s)?|secret|token|session" + INVISIBLE + "id"
                + "|access" + INVISIBLE + "key)" + INVISIBLE + "\\s*(?:[:=：＝]|为|是)\\s*" + QUOTE
                + "[A-Za-z0-9._~+/=\\-%]{8,}" + QUOTE));
        m.put("JWT_TRIPLET", Pattern.compile("[A-Za-z0-9_" + "\\-%]{12,}\\.[A-Za-z0-9_"
                + "\\-%]{8,}\\.[A-Za-z0-9_" + "\\-%]{8,}"));
        // 个人数据（形制判定，见类 javadoc 的取舍说明）
        m.put("CN_MOBILE", Pattern.compile("(?<!\\d)(?:\\+?86" + INVISIBLE + ")?1[3-9]"
                + INVISIBLE + "\\d" + INVISIBLE + "[\\s\\-%]?\\d{4}[\\s\\-%]?\\d{4}(?!\\d)"));
        // 位数账：6（区划）＋8（出生）＋3（顺序）＋1（校验）＝18。首版多加一位 \d 变成 19 位判据，
        // 导致 18 位标准号整体漏判（探针 case16 实测 hits=0）。
        m.put("CN_ID_CARD_SHAPE", Pattern.compile("(?<!\\d)\\d{6}[\\s\\-%]?(?:19|20)\\d{2}"
                + "[\\s\\-%]?(?:0[1-9]|1[0-2])[\\s\\-%]?(?:0[1-9]|[12]\\d|3[01])[\\s\\-%]?\\d{3}"
                + "[\\s\\-%]?[\\dXx](?!\\d)"));
        m.put("EMAIL", Pattern.compile("[A-Za-z0-9._%+\\-]{2,}@[A-Za-z0-9.\\-]{2,}"
                + "\\.[A-Za-z]{2,}"));
        m.put("BASE64_WRAPPED", Pattern.compile("(?!)")); // 占位：由 base64WrappedPass 触发，名单封闭用
        return m;
    }

    /** 原因链（含 self-reference 防护，深度上限 8）。 */
    private static List<Throwable> causeChain(Throwable ex) {
        List<Throwable> chain = new ArrayList<>();
        Throwable cur = ex;
        int guard = 0;
        while (cur != null && guard++ < 8) {
            chain.add(cur);
            Throwable next = cur.getCause();
            if (next == cur) {
                break;
            }
            cur = next;
        }
        return chain;
    }
}
