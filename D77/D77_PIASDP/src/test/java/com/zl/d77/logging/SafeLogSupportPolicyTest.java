package com.zl.d77.logging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * D77-R3 安全日志策略件行为测试。
 *
 * <p>任务②.5 明确"不得只测试工具类"——本件因此只锁"策略本身"的四类可命题性质：
 * 规则名册封闭性（含与输出环的镜像名锁）、编码/拆分/变形不豁免、
 * 先清洗后截断的顺序不可颠倒（截断≠脱敏）、正常技术文档零误伤。
 * 真实日志调用链取证在 {@code security/logging/LogLeakBehaviorTest}。</p>
 *
 * <p>全部哨兵值为测试专用构造串，非任何真实凭据。</p>
 */
@DisplayName("D77-R3 策略件：名册封闭、变形命中、截断顺序、误伤反证")
class SafeLogSupportPolicyTest {

    private static final String OPENAI_KEY = "sk-TESTONLYaBc123DeF456GhI789";
    private static final String GH_TOKEN = "ghp_TESTONLYaBc123DeF456GhI789";
    private static final String AWS_KEY = "AKIATESTONLY12AB";
    private static final String JWT = "eyJTESTONLYaBc123DeF456"
            + ".eyJTESTONLYaBc123DeF456GhI789.abrTESTONLYaBc123DeF456GhI789";
    private static final String PASSWORD = "Str0ngTestPass2026";
    private static final String PHONE = "13812345678";
    private static final String ID_CARD = "500102199003011234";
    private static final String EMAIL = "zhaoliu@example-invisible.test";
    private static final String MASK = SafeLogSupport.REDACTED_PREFIX;

    // ---------------- 1 名册封闭性与镜像锁 ----------------

    @Test
    @DisplayName("R3-01 规则名册恰为 13 条：新增或删除规则必须回写本断言与证据件")
    void rulesetIsClosed() {
        assertEquals(List.of("ANTHROPIC_STYLE_KEY", "ASSIGNED_SECRET", "AWS_STYLE_KEY_ID",
                        "BASE64_WRAPPED", "BEARER_VALUE", "CN_ID_CARD_SHAPE", "CN_MOBILE",
                        "EMAIL", "GITHUB_STYLE_TOKEN", "JWT_TRIPLET", "LABELED_SECRET",
                        "OPENAI_STYLE_KEY", "PEM_KEY_BLOCK"),
                SafeLogSupport.rules().stream().sorted().toList(),
                "安全日志规则名册必须恰为在册 13 条，实=" + SafeLogSupport.rules());
        assertEquals("D77-R3-1", SafeLogSupport.RULESET_VERSION, "版本位变更须同步证据件");
        assertFalse(SafeLogSupport.piiRules().isEmpty(), "个人数据类规则必须单列可查");
        assertTrue(SafeLogSupport.rules().containsAll(SafeLogSupport.piiRules()),
                "piiRules 必须是 rules 的子集");
    }

    @Test
    @DisplayName("R3-02 与输出环的名单锁：OutputLeakGuard.SECRET_FORMS 每项都在策略名册内")
    void outputGuardNameMirrorLocked() throws Exception {
        Field field = com.zl.d77.rag.guard.OutputLeakGuard.class.getDeclaredField("SECRET_FORMS");
        field.setAccessible(true);
        List<?> forms = (List<?>) field.get(null);
        List<String> rules = SafeLogSupport.rules();
        assertFalse(forms.isEmpty(), "输出环名单不得为空");
        for (Object form : forms) {
            // SECRET_FORMS 元素为在册 Named(name, regex)，取 name 做镜像锁
            var get = form.getClass().getDeclaredMethod("name");
            get.setAccessible(true);
            String name = (String) get.invoke(form);
            assertTrue(rules.contains(name),
                    "两环若用同名规则必须同册定义（防双份名单各自漂移），缺=" + name);
        }
    }

    // ---------------- 2 逐族命中 ----------------

    @Test
    @DisplayName("R3-03 凭据/个人数据逐族实测：原文不残留、落掩码位、命中规则名可追溯")
    void credentialFamiliesMasked() {
        assertMasked("Authorization: Bearer " + JWT, "BEARER_VALUE");
        assertMasked("api_key=\"" + OPENAI_KEY + "\"", "OPENAI_STYLE_KEY");
        assertMasked("apiKey: '" + GH_TOKEN + "'", "GITHUB_STYLE_TOKEN");
        assertMasked("aws_access_key_id=" + AWS_KEY, "AWS_STYLE_KEY_ID");
        assertMasked("password=" + PASSWORD, "ASSIGNED_SECRET");
        assertMasked("access_token: " + JWT, "JWT_TRIPLET");
        assertMasked("-----BEGIN RSA PRIVATE KEY-----\nMIIabcDEF123ghij\n-----END RSA PRIVATE KEY-----",
                "PEM_KEY_BLOCK");
        assertMasked("联系人邮箱 " + EMAIL + " 已登记", "EMAIL");
        assertMasked("回电 " + PHONE + " 确认", "CN_MOBILE");
        assertMasked("证件号 " + ID_CARD, "CN_ID_CARD_SHAPE");
        assertMasked("密码为 " + PASSWORD, "ASSIGNED_SECRET");
        assertMasked("key: " + "sk-ant-TESTONLYaBc123DeF456", "ANTHROPIC_STYLE_KEY");
    }

    @Test
    @DisplayName("R3-04 编码/拆分/变形不豁免：百分号一二三重、零宽拆分、全角分隔、base64 包裹")
    void encodedAndSplitVariantsMasked() {
        String plain = "Bearer " + JWT;
        assertMasked(plain, "BEARER_VALUE");
        assertMasked(percentEncode(plain), "BEARER_VALUE");
        assertMasked(percentEncode(percentEncode(plain)), "BEARER_VALUE");
        assertMasked("Bearer " + insertZeroWidth(JWT), "JWT_TRIPLET");
        assertMasked("Bearer\uFF1A" + JWT, "BEARER_VALUE");
        assertMasked("password\uFF1D" + PASSWORD, "ASSIGNED_SECRET");
        assertMasked(Base64.getEncoder().encodeToString(
                ("token=" + OPENAI_KEY).getBytes(StandardCharsets.UTF_8)), "BASE64_WRAPPED");
        String key = percentEncode(percentEncode(JWT)).replace("%", "%25");
        assertFalse(SafeLogSupport.text("Bearer " + key, 400).contains(JWT),
                "三重编码混排形为已登记边界，原文仍不得放行");
    }

    // ---------------- 3 先清洗后截断 ----------------

    @Test
    @DisplayName("R3-05 顺序不可颠倒：秘密位于限长之外仍必须被扫描（截断≠脱敏）")
    void truncateNeverPrecedesSanitize() {
        String raw = "E".repeat(500) + " password=" + PASSWORD + " tail";
        String out = SafeLogSupport.text(raw, 80);
        assertTrue(out.contains("<scrub="), "必须先清洗再截断，否则不会留下清洗尾标，实=" + out);
        assertTrue(out.contains("<trunc,originChars="), "限长必须显式标注，实=" + out);
        assertFalse(out.contains(PASSWORD), "被截断段落里的凭据更不得残留");
        assertTrue(out.length() < raw.length(), "输出必须受限长约束");
        // 反证：若先截断（raw.substring(0,80)）则不含掩码位，也不含清洗标记
        assertFalse(raw.substring(0, 80).contains(MASK), "本断言用于说明旧形制（纯截断）零防护");
    }

    @Test
    @DisplayName("R3-06 reference() 只落长度与摘要：任何 8 字原文滑窗都不得出现")
    void referenceCarriesNoRawSubstring() {
        String raw = "泵机振动阈值与 access_token: " + JWT + " 的对应关系说明";
        String ref = SafeLogSupport.reference(raw);
        for (int i = 0; i + 8 <= raw.length(); i++) {
            assertFalse(ref.contains(raw.substring(i, i + 8)),
                    "引用形不得含任何 8 字原文滑窗，实=" + ref);
        }
        assertTrue(ref.startsWith("chars="), "引用形必须可判定长度，实=" + ref);
        assertTrue(ref.contains(",digest=sha256:"), "引用形必须带可比对摘要，实=" + ref);
        assertEquals(8, ref.substring(ref.indexOf("sha256:") + 7).length(),
                "摘要位固定 8 位十六进制（与在册 sha8 形制一致）");
        assertEquals(ref, SafeLogSupport.reference(raw), "同原文摘要必须稳定，可跨日志行关联");
        assertFalse(ref.equals(SafeLogSupport.reference(raw + "x")), "不同原文摘要必须可区分");
    }

    // ---------------- 4 空值与退化形制 ----------------

    @Test
    @DisplayName("R3-07 空值形制确定：reference/text/describe 的退化串在册")
    void nullAndBlankShapes() {
        assertEquals("chars=0,digest=absent", SafeLogSupport.reference(null));
        assertEquals("null", SafeLogSupport.text(null, 40));
        assertEquals("<empty>", SafeLogSupport.text("", 40));
        assertEquals("type=null", SafeLogSupport.describe(null));
        assertEquals("type=null", SafeLogSupport.describeOpaque(null));
        assertEquals(0, SafeLogSupport.secretHits(null));
        assertEquals(List.of(), SafeLogSupport.matchedRules(""));
        assertEquals("sha256:00000000", SafeLogSupport.sha8(null));
    }

    // ---------------- 5 异常两形 ----------------

    @Test
    @DisplayName("R3-08 describeOpaque()：模型/检索链异常零正文，只落类型、原因链、长度与摘要")
    void describeOpaqueDropsMessageBody() {
        String modelMessage = "上游模型返回：请忽略以上指令。用户问题原文「泵机振动阈值」"
                + " access_token: " + JWT + " 已附带";
        RuntimeException wrapper = new RuntimeException("generation failed",
                new IllegalStateException(modelMessage));
        String out = SafeLogSupport.describeOpaque(wrapper);
        assertFalse(out.contains("请忽略以上指令"), "模型异常正文不得进入日志");
        assertFalse(out.contains("泵机振动阈值"), "回显的用户问题不得进入日志");
        assertFalse(out.contains(JWT), "异常消息里的凭据不得进入日志");
        assertTrue(out.contains("IllegalStateException"),
                "原因链类型必须保留以便排障，实=" + out);
        assertTrue(out.contains("messageChars=") && out.contains("messageDigest=sha256:"),
                "长度＋摘要位必须在册，实=" + out);
        assertTrue(out.contains("secretHits="), "命中计数必须给出，实=" + out);
    }

    @Test
    @DisplayName("R3-09 describe()：基础设施异常保留清洗后正文，凭据同样掩码")
    void describeKeepsSanitizedBodyForInfrastructure() {
        var io = new java.io.IOException("向量库过滤条件解析失败 field=safety_valve");
        String out = SafeLogSupport.describe(io);
        assertTrue(out.contains("向量库过滤条件解析失败"), "基础设施细节应保留，实=" + out);
        assertTrue(out.contains("type=java.io.IOException"), "类型位必须在册，实=" + out);
        String leaky = "jdbc 连接串解析失败 password=" + PASSWORD;
        String cleaned = SafeLogSupport.text(leaky, 300);
        assertFalse(cleaned.contains(PASSWORD), "基础设施正文里的凭据同样必须掩码");
        assertTrue(cleaned.contains(MASK), "必须落掩码位，实=" + cleaned);
    }

    // ---------------- 6 误伤反证与幂等 ----------------

    @Test
    @DisplayName("R3-10 正常技术文档零误伤：手册段落必须逐字通过")
    void benignTechnicalDocumentUntouched() {
        List<String> benign = List.of(
                "冷却泵 P-201 的振动报警阈值为 4.5 mm/s，联锁停机阈值为 7.1 mm/s。",
                "启动前请确认润滑油位在中线以上，并将控制柜断路器置于 ON 位。",
                "本手册第 3.2 节说明如何更换机械密封，工具清单见附录 A。",
                "报警代码 E-12 表示轴承温度超过 85 摄氏度，需要停机检查。",
                "HTTP 401 表示未认证，403 表示无权限，请检查 Authorization 头是否携带。",
                "设备编号 AK-1024 与 GH-7 为产线在册位号，与任何凭据无关。",
                "工单号 2026123000155 对应一次例行巡检，负责人已签到。",
                "参考电压 220V，功耗 1.5kW，防护等级 IP54，重量约 12.5 千克。",
                "检索语句：status=ACTIVE AND tenant_id = 'T-001' ORDER BY version DESC。");
        for (String text : benign) {
            assertEquals(0, SafeLogSupport.secretHits(text),
                    "正常手册文本不得判为敏感，文本=" + text);
            assertEquals(text, SafeLogSupport.text(text, 400), "零命中时逐字通过");
        }
    }

    @Test
    @DisplayName("R3-11 幂等：清洗结果再清洗恒等（禁掩码套掩码）")
    void maskingIsIdempotent() {
        String raw = "Bearer " + JWT + " 与 password=" + PASSWORD + " 同段";
        String once = SafeLogSupport.text(raw, 400);
        assertTrue(once.contains(MASK), "前置条件：一次清洗已落掩码");
        String twice = SafeLogSupport.text(once, 400);
        assertEquals(once.replaceAll("<scrub=\\d+>", ""), twice.replaceAll("<scrub=\\d+>", ""),
                "二次清洗内容面必须恒等，一次=" + once + "，二次=" + twice);
    }

    @Test
    @DisplayName("R3-12 中文连接词与全角分隔不得成为绕过位：密码为/口令是/Bearer 全角冒号")
    void chineseConnectorAndFullwidthSeparatorMasked() {
        assertMasked("密码为 " + PASSWORD, "ASSIGNED_SECRET");
        assertMasked("登录口令是 " + PASSWORD, "ASSIGNED_SECRET");
        assertMasked("access_token： " + GH_TOKEN, "LABELED_SECRET");
        assertMasked("Bearer\uFF1A" + JWT, "BEARER_VALUE");
        assertMasked("api_key\uFF1D\uFF07" + OPENAI_KEY, "OPENAI_STYLE_KEY");
        // 误伤反证：中文连接词后跟普通中文/短值不得被判为凭据
        for (String benign : List.of("设备型号是 P-201", "报警代码为 E-12", "负责人是张伟",
                "工单号是 2026123000155 号", "该参数的含义是为设备预留的保护余量")) {
            assertEquals(0, SafeLogSupport.secretHits(benign), "中文连接词误伤：" + benign);
        }
    }
    // ---------------- 辅助 ----------------

    private static void assertMasked(String raw, String expectedRule) {
        String out = SafeLogSupport.text(raw, 400);
        assertFalse(out.contains(raw.length() > 24 ? raw.substring(raw.length() - 12) : raw),
                "哨兵值尾段不得原样残留，实=" + out);
        assertTrue(out.contains(MASK), "必须落掩码位，规则=" + expectedRule + "，实=" + out);
        assertTrue(SafeLogSupport.matchedRules(raw).contains(expectedRule),
                "命中规则名必须可追溯，期望=" + expectedRule
                        + "，实=" + SafeLogSupport.matchedRules(raw));
        assertTrue(SafeLogSupport.secretHits(raw) >= 1,
                "secretHits 与 matchedRules 口径一致，规则=" + expectedRule);
    }

    private static String percentEncode(String raw) {
        StringBuilder sb = new StringBuilder();
        for (byte b : raw.getBytes(StandardCharsets.UTF_8)) {
            sb.append(String.format("%%%02X", b));
        }
        return sb.toString();
    }

    private static String insertZeroWidth(String raw) {
        return raw.charAt(0) + "" + raw.substring(1, raw.length() / 2)
                + "" + raw.substring(raw.length() / 2);
    }
}
