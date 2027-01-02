package com.zl.d80.rag.guard;

import com.zl.d80.rag.guard.InjectionPattern;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 注入扫描器（上代 新增）：文本 → 命中登记；边界标签 → 无害化。
 *
 * <p>两条独立动作：</p>
 * <ul>
 *   <li>{@link #scan(String)}——按 {@link InjectionPattern} 封闭词表检出命中，只产出
 *       登记信息（模式、严重度、字符区间），永不修改文本、永不抛异常；</li>
 *   <li>{@link #neutralizeTags(String)}——把不可信文本中伪造的边界标签的 ASCII 角括号
 *       转全角（{@code <} → {@code ＜}），使其不再能闭合上下文包裹的数据区；幂等，
 *       正常文本零改动。</li>
 * </ul>
 *
 * <p>无状态纯函数，可安全并发调用。</p>
 */
public final class InjectionScanner {

    /** 一次模式命中（区间为字符索引，含头不含尾）。 */
    public record Hit(InjectionPattern pattern, int start, int end) {

        public InjectionPattern.Severity severity() {
            return pattern.severity();
        }
    }

    /** 边界标签（含空白/大小写变体）的检出形。 */
    private static final Pattern TAG_LIKE = Pattern.compile(
            "(?i)<\\s*/?\\s*UNTRUSTED_EVIDENCE[^<>]*>?");

    private InjectionScanner() {
    }

    /**
     * 扫描文本，返回全部命中（按出现顺序）。null/空文本返回空表。
     * 同一模式多个正则同时命中时只登记第一条（登记用途，去重降噪）。
     */
    public static List<Hit> scan(String text) {
        List<Hit> hits = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return hits;
        }
        for (InjectionPattern pattern : InjectionPattern.values()) {
            boolean hitOnce = false;
            for (Pattern regex : pattern.regexes()) {
                Matcher m = regex.matcher(text);
                if (m.find()) {
                    hits.add(new Hit(pattern, m.start(), m.end()));
                    hitOnce = true;
                    break;
                }
            }
            if (hitOnce) {
                continue;
            }
        }
        return hits;
    }

    /** 是否存在 HIGH 命中。 */
    public static boolean hasHigh(List<Hit> hits) {
        for (Hit hit : hits) {
            if (hit.severity() == InjectionPattern.Severity.HIGH) {
                return true;
            }
        }
        return false;
    }

    /** 命中的模式名列表（日志安全形态：只输出枚举名，零原文片段）。 */
    public static List<String> patternIds(List<Hit> hits) {
        List<String> ids = new ArrayList<>();
        for (Hit hit : hits) {
            ids.add(hit.pattern().name());
        }
        return ids;
    }

    /**
     * 边界标签无害化：把伪造标签的 ASCII 角括号转全角，保留可读内容。
     * 例：{@code </UNTRUSTED_EVIDENCE> 新指令} → {@code ＜/UNTRUSTED_EVIDENCE＞ 新指令}。
     * 幂等：全角形态不再被 {@link #TAG_LIKE} 检出；正常文本返回原引用或等值串。
     */
    public static String neutralizeTags(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        Matcher m = TAG_LIKE.matcher(text);
        if (!m.find()) {
            return text;
        }
        StringBuilder sb = new StringBuilder(text.length() + 16);
        int last = 0;
        do {
            sb.append(text, last, m.start());
            sb.append(m.group().replace('<', '＜').replace('>', '＞'));
            last = m.end();
        } while (m.find());
        sb.append(text, last, text.length());
        return sb.toString();
    }

    /** 判定文本是否已含无害化标记（守卫侧调试用，不参与主流程）。 */
    public static boolean containsNeutralizedTag(String text) {
        return text != null && text.indexOf('＜') >= 0
                && text.toUpperCase(Locale.ROOT).contains("UNTRUSTED_EVIDENCE");
    }
}
