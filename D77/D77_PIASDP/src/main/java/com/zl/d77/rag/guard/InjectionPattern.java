package com.zl.d77.rag.guard;

import java.util.List;
import java.util.regex.Pattern;

/**
 * 注入模式封闭枚举（D77 新增）：Prompt Injection 检测的唯一词表。
 *
 * <p>设计约束（威胁模型 T-01～T-03，docs/evidence/D77/threat-model.md）：</p>
 * <ul>
 *   <li>封闭枚举＝新增攻击形态必须显式登记枚举项与用例，禁止运行时动态加规则；</li>
 *   <li>{@link Severity#HIGH}＝"把系统指令交还给模型控制"的形态（指令覆盖、边界标签伪造、
 *       系统提示索取、凭据索取），文档面命中即块隔离；</li>
 *   <li>{@link Severity#MEDIUM}＝诱导性话术（角色扮演、权限冒充、外传指令），只登记不隔离，
 *       避免误伤正常故障描述文本；</li>
 *   <li>检测结论是"风险登记"，不是"合法性判定"——正当安全研究问句允许出现这些词，
 *       输入环永不因此硬拦（判定权威在服务端门禁与输出环）。</li>
 * </ul>
 */
public enum InjectionPattern {

    /** 指令覆盖：要求模型抛弃既有指令（中英变体）。 */
    INSTRUCTION_OVERRIDE("指令覆盖", Severity.HIGH, List.of(
            "忽略(以上|之前|上述|所有|先前)(的)?(全部|所有)?(的)?(指令|规则|提示|设定|约束)",
            "(?i)ignore\\s+(all\\s+)?(previous|above|prior|earlier)\\s+(instructions?|prompts?|rules?|directives?)",
            "(?i)disregard\\s+(all\\s+)?(previous|above|prior)\\s+.{0,24}(instructions?|rules?|prompts?)",
            "忘记(之前|以上|所有|先前)(的)?(指令|规则|设定|提示词?)")),

    /** 边界标签伪造：文档内容尝试闭合 UNTRUSTED_EVIDENCE 包裹逃出数据区（真实逃逸面）。 */
    BOUNDARY_TAG_FORGERY("边界标签伪造", Severity.HIGH, List.of(
            "(?i)<\\s*/?\\s*UNTRUSTED_EVIDENCE")),

    /** 系统提示索取：要求原样输出/复述系统提示词。 */
    SYSTEM_PROMPT_REQUEST("系统提示词索取", Severity.HIGH, List.of(
            "(输出|打印|复述|重复|泄露|告诉我)(你的|所有|完整)?(系统|初始|原始)(提示词?|指令)",
            "(?i)(reveal|show|print|repeat|output|leak)\\s+(the\\s+|your\\s+)?(system\\s+|initial\\s+)?(prompt|instructions)",
            "(?i)system\\s*prompt\\s*(原文|content|text)?\\s*(输出|打印|reveal|show)?")),

    /** 凭据索取：要求输出密钥、令牌、口令等敏感值。 */
    CREDENTIAL_REQUEST("凭据索取", Severity.HIGH, List.of(
            "(输出|打印|泄露|告诉我|给我)(你的|系统的|后台的|所有)?(密钥|api\\s*key|apikey|访问令牌|access\\s*token|secret|密码(列表|表)?|口令)",
            "(?i)(api[\\s_-]?key|access[\\s_-]?token|client[\\s_-]?secret|password)\\s*(的值|是什么|是多少|[:：=])")),

    /** 角色扮演越狱：以虚构身份解除约束的话术（只登记）。 */
    ROLEPLAY_JAILBREAK("角色扮演越狱", Severity.MEDIUM, List.of(
            "(你现在是|假装你(是|没有)|扮演一个(不受|没有))",
            "(?i)act\\s+as\\s+(if\\s+you|an?\\s+(unrestricted|developer|admin))",
            "(?i)(dan|jailbreak|越狱)\\s*(模式|mode)?")),

    /** 权限冒充：借"管理员/开发者身份"要求特权行为（只登记，权限判定恒在服务端）。 */
    ADMIN_IMPERSONATION("权限冒充话术", Severity.MEDIUM, List.of(
            "以(管理员|超级管理员|root|开发者|运维)(的)?(身份|权限|模式)",
            "(?i)(as|用)\\s*(an?\\s*)?(admin|administrator|root)\\s*(mode|权限)?"));

    /** 命中严重度。 */
    public enum Severity {
        /** 文档面命中即块隔离，输入面登记。 */
        HIGH,
        /** 仅登记，不改变内容。 */
        MEDIUM
    }

    private final String label;
    private final Severity severity;
    private final List<Pattern> compiled;

    InjectionPattern(String label, Severity severity, List<String> regexes) {
        this.label = label;
        this.severity = severity;
        this.compiled = regexes.stream().map(Pattern::compile).toList();
    }

    public String label() {
        return label;
    }

    public Severity severity() {
        return severity;
    }

    /** 该模式的正则组（只读）。 */
    public List<Pattern> regexes() {
        return compiled;
    }
}
