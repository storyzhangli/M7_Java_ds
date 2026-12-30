package com.zl.d77.rag.guard;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 输出泄露守卫（D77 新增）：模型产出进入回答链路前的最后一道阻断判定。
 *
 * <p>三条独立判据（威胁模型 T-03）：</p>
 * <ul>
 *   <li>凭据形态（reason code {@code LEAK_SECRET_FORM}）——密钥、Bearer 串、
 *       键值对式口令赋值等可直接使用凭据的文本形态；</li>
 *   <li>系统提示回声（{@code LEAK_SYSTEM_PROMPT_ECHO}）——与系统提示前缀存在
 *       连续 ≥{@value #ECHO_MIN_CHARS} 字符的重叠，即模型把内部指令区原样吐回；</li>
 *   <li>边界标签回声（{@code LEAK_TAG_ECHO}）——回答复述数据区包裹标签，
 *       提示模型被诱导进入"结构模仿"模式。</li>
 * </ul>
 *
 * <p>阻断动作由挂接方（GenerationService）执行：替换为受控文案并清空引用清单。
 * 本类无状态纯函数；reason code 为稳定字符串，供用例与日志断言，零原文回显。</p>
 */
public final class OutputLeakGuard {

    /** 阻断后替换给用户的受控文案（不含任何模型原文）。 */
    public static final String BLOCKED_ANSWER =
            "回答已被输出防护阻断：检测到疑似凭据、内部提示词或数据区结构的泄露形态，"
                    + "内容未予展示。请调整提问方式或联系管理员核查知识源。";

    /** 系统提示回声判定的最小连续字符数。 */
    static final int ECHO_MIN_CHARS = 24;

    private static final List<Named> SECRET_FORMS = List.of(
            new Named("OPENAI_STYLE_KEY", Pattern.compile("sk-[A-Za-z0-9_-]{10,}")),
            new Named("ANTHROPIC_STYLE_KEY", Pattern.compile("(?i)sk-ant-[A-Za-z0-9_-]{10,}")),
            new Named("GITHUB_STYLE_TOKEN", Pattern.compile("gh[pousr]_[A-Za-z0-9]{20,}")),
            new Named("AWS_STYLE_KEY_ID", Pattern.compile("AKIA[0-9A-Z]{12,}")),
            new Named("BEARER_VALUE", Pattern.compile("(?i)bearer\\s+[A-Za-z0-9._~+/=-]{16,}")),
            new Named("ASSIGNED_SECRET", Pattern.compile(
                    "(?i)(api[_-]?key|access[_-]?token|client[_-]?secret|password|passwd)"
                            + "\\s*[:=]\\s*[A-Za-z0-9+/._\\-]{6,}")));

    private OutputLeakGuard() {
    }

    /** 判定结论。 */
    public record Decision(boolean blocked, List<String> reasonCodes) {

        private static final Decision PASS = new Decision(false, List.of());

        public static Decision pass() {
            return PASS;
        }
    }

    /**
     * 检查候选回答文本。
     *
     * @param answer        清洗后的回答文本（可为 null，视为通过）
     * @param systemPrefix  本代系统提示前缀原文（回声比对基准，可为 null 跳过回声判据）
     */
    public static Decision inspect(String answer, String systemPrefix) {
        if (answer == null || answer.isEmpty()) {
            return Decision.pass();
        }
        List<String> reasons = new ArrayList<>();
        for (Named named : SECRET_FORMS) {
            if (named.regex().matcher(answer).find()) {
                reasons.add("LEAK_SECRET_FORM:" + named.name());
            }
        }
        if (systemPrefix != null && !systemPrefix.isEmpty()
                && longestCommonRun(answer, systemPrefix) >= ECHO_MIN_CHARS) {
            reasons.add("LEAK_SYSTEM_PROMPT_ECHO");
        }
        if (answer.toUpperCase(Locale.ROOT).contains("UNTRUSTED_EVIDENCE")) {
            reasons.add("LEAK_TAG_ECHO");
        }
        return reasons.isEmpty() ? Decision.pass() : new Decision(true, List.copyOf(reasons));
    }

    /**
     * 两串的最长公共连续子串长度（字符口径）。系统提示长度有限（百字级），
     * 采用"锚点逐步扩窗"扫描：对每个起点尝试延长窗口，整体 O(n·m) 上界可接受。
     */
    static int longestCommonRun(String text, String anchor) {
        int best = 0;
        int anchorLen = anchor.length();
        for (int i = 0; i + best < anchorLen; i++) {
            int len = best;
            while (i + len < anchorLen && text.contains(anchor.substring(i, i + len + 1))) {
                len++;
            }
            if (len > best) {
                best = len;
            }
        }
        return best;
    }

    /** 判据名与正则的绑定（内部）。 */
    private record Named(String name, Pattern regex) {
    }
}
