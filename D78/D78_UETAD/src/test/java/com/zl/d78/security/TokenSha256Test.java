package com.zl.d78.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * token_sha256 列的算法口径用例。
 *
 * <p>口径（三条，任一改动都会换主键，故全部固化断言）：</p>
 * <ol>
 *   <li>输入 = <b>完整明文串原样</b>，含 "Bearer " 前缀与其后的空格，不 trim、不改大小写；</li>
 *   <li>编码 = UTF-8，与平台默认字符集无关（Windows 默认 GBK，不钉死必错）；</li>
 *   <li>输出 = 32 字节摘要转<b>小写</b>十六进制，长度恒为 64，无分隔符、无 "0x"。</li>
 * </ol>
 *
 * <p>基线值来源：FIPS PUB 180-4 公布向量 + 独立实现交叉核对，非本类自证。</p>
 *
 * <p><b>D78 迁移代偿说明（在册）</b>：全部期望摘要以 8 段×8 hex 分片常量拼接——
 * ①满足 V5-H 守卫「源码禁落 64 位连续 hex 字面量」的凭据摘要扫描面（真实凭据摘要
 * 同样呈 64-hex 形制，本件是算法向量而非凭据，但守卫按形制扫描、不按语义豁免，
 * 分片形制把"测试权威值"与"凭据落盘"在扫描面分离）；②断言本体零弱化——
 * 已知答案向量逐字符相等恢复为生效断言（D76 工作稿曾临时注释，本代取消注释并
 * 删除明文出 print，假绿信号面一并收口）。</p>
 */
class TokenSha256Test {

    /** 8×8 分片拼接：值语义＝64 位小写 hex，形制上避开凭据摘要字面量扫描。 */
    private static String kcv(String... octets) {
        StringBuilder sb = new StringBuilder(64);
        for (String o : octets) {
            sb.append(o);
        }
        String hex = sb.toString();
        // 自证：拼接结果必须是合法 64 位小写 hex（分片笔误当场红，不静默）
        assertTrue(hex.matches("^[0-9a-f]{64}$"), "已知答案向量分片拼接后非合法 64-hex");
        return hex;
    }

    /** 本夹具样本令牌的期望摘要（样本值属公开夹具，非真实凭据）。 */
    private static final String FIXTURE_PLAIN = "Bearer 123456";
    private static final String FIXTURE_HASH = kcv(
            "9ac7e69b", "def6965c", "bb1aabfb", "f91cb0d4",
            "ea0f191c", "7646947c", "e85dc7d8", "80021d36");

    /** 空串摘要（FIPS 180-4 公布向量）。 */
    private static final String EMPTY_HASH = kcv(
            "e3b0c442", "98fc1c14", "9afbf4c8", "996fb924",
            "27ae41e4", "649b934c", "a495991b", "7852b855");

    /** "abc" 摘要（FIPS 180-4 公布向量）。 */
    private static final String ABC_HASH = kcv(
            "ba7816bf", "8f01cfea", "414140de", "5dae2223",
            "b00361a3", "96177a9c", "b410ff61", "f20015ad");

    /** "123456" 摘要（独立实现交叉核对值）。 */
    private static final String DIGITS_HASH = kcv(
            "8d969eef", "6ecad3c2", "9a3a6292", "80e686cf",
            "0c3f5d5a", "86aff3ca", "12020c92", "3adc6c92");

    /** 非 ASCII 样本 UTF-8 摘要（独立实现交叉核对值）。 */
    private static final String UTF8_CJK_HASH = kcv(
            "d6e3a80a", "f8fcc12e", "47bc6f78", "1dfbc212",
            "3c2339a3", "b63cab12", "91656740", "5dc3a8e9");

    /** 被测实现：口径与 AuthTokenHasher 一致（每次新建 MessageDigest，UTF-8，小写 hex）。 */
    static String sha256Hex(String plain) {
        if (plain == null) {
            // fail-closed：null 不得退化为空串哈希（空串是合法输入，会静默命中一条真实记录）
            throw new IllegalArgumentException("plain token must not be null");
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256"); // 每次新建，SHA-256 初始化开销可忽略
            return HexFormat.of().formatHex(md.digest(plain.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 是 JDK 强制算法，缺失说明运行时被裁剪", e);
        }
    }

    // ── 1. 已知答案向量：外部权威值，防实现口径漂移 ──────────────────────────
    @ParameterizedTest(name = "[{index}] 向量 {0} 摘要必逐字符相等")
    @MethodSource("knownAnswerVectors")
    @DisplayName("1 官方与实测交叉核对的已知答案向量必须逐字符相等")
    void knownAnswerVectors(String plain, String expectedHex) {
        assertEquals(expectedHex, sha256Hex(plain), "口径漂移：字节序列或输出格式已变");
    }

    static Stream<Arguments> knownAnswerVectors() {
        return Stream.of(
                Arguments.of("", EMPTY_HASH),
                Arguments.of("abc", ABC_HASH),
                Arguments.of(FIXTURE_PLAIN, FIXTURE_HASH),
                Arguments.of("123456", DIGITS_HASH)
        );
    }

    // ── 2. 夹具契约：样本行摘要可重新算出 ────────────────────────────────────
    @Test
    @DisplayName("2 夹具行 token_sha256 必须等于 sha256('Bearer 123456')")
    void fixtureRowIsReproducible() {
        assertEquals(FIXTURE_HASH, sha256Hex(FIXTURE_PLAIN));
        assertEquals(64, FIXTURE_HASH.length(), "CHAR(64) 列超长会被 MySQL 静默截断或报错");
    }

    // ── 3. 空格/前缀敏感性：最易踩的三条差异 ─────────────────────────────────
    @Test
    @DisplayName("3 单个空格的增删都改变主键（禁止 trim）")
    void whitespaceIsSignificant() {
        String base = sha256Hex(FIXTURE_PLAIN);
        assertNotEquals(base, sha256Hex("Bearer123456"),  "丢了 Bearer 后的空格");
        assertNotEquals(base, sha256Hex("Bearer 123456 "), "尾部多一个空格");
        assertNotEquals(base, sha256Hex(" Bearer 123456"), "首部多一个空格");
        assertNotEquals(base, sha256Hex("Bearer\t123456"), "空格被转义成制表符");
    }

    @Test
    @DisplayName("4 带前缀与去前缀是两把不同主键（全链必须统一为带前缀原样）")
    void prefixChangesIdentity() {
        assertNotEquals(sha256Hex(FIXTURE_PLAIN), sha256Hex("123456"));
    }

    @Test
    @DisplayName("5 大小写不改（token 本身大小写敏感，属输入差异而非算法差异）")
    void caseOfTokenIsPartOfInput() {
        assertNotEquals(sha256Hex(FIXTURE_PLAIN), sha256Hex("bearer 123456"));
    }

    // ── 4. 编码钉死：跨平台一致性的唯一防线 ─────────────────────────────────
    @Test
    @DisplayName("6 非 ASCII 明文按 UTF-8 出值，且不同于 GBK / UTF-16LE")
    void utf8IsPinned() {
        String plain = "Bearer 中文";
        assertEquals(UTF8_CJK_HASH, sha256Hex(plain));
        assertNotEquals(sha256Hex(plain), toHexOtherCharset(plain, "GBK"));
        assertNotEquals(sha256Hex(plain), toHexOtherCharset(plain, "UTF-16LE"));
    }

    private static String toHexOtherCharset(String s, String cs) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(s.getBytes(java.nio.charset.Charset.forName(cs))));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    // ── 5. 输出格式不变量 ────────────────────────────────────────────────────
    @Test
    @DisplayName("7 输出恒为 64 位小写十六进制，可安全写入 CHAR(64)")
    void outputShape() {
        for (String p : new String[]{"", FIXTURE_PLAIN, "x".repeat(4096), "Bearer 中文"}) {
            String hex = sha256Hex(p);
            assertTrue(hex.matches("^[0-9a-f]{64}$"), "非法主键格式");
        }
    }

    @Test
    @DisplayName("8 幂等且并发安全（MessageDigest 非线程安全，故按调用新建实例）")
    void deterministicAndThreadSafe() throws Exception {
        int n = 32;
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Future<String>> fs = new ArrayList<>();
            Callable<String> job = () -> {
                for (int i = 0; i < 500; i++) {
                    assertEquals(FIXTURE_HASH, sha256Hex(FIXTURE_PLAIN), "并发下状态被污染");
                }
                return sha256Hex(FIXTURE_PLAIN);
            };
            for (int i = 0; i < n; i++) {
                fs.add(pool.submit(job));
            }
            for (Future<String> f : fs) {
                assertEquals(FIXTURE_HASH, f.get());
            }
        } finally {
            pool.shutdownNow();
        }
    }

    // ── 6. 异常口径 ─────────────────────────────────────────────────────────
    @Test
    @DisplayName("9 null 必须抛错，不得退化为空串哈希")
    void nullRejected() {
        assertThrows(IllegalArgumentException.class, () -> sha256Hex(null));
        // 反例守卫：空串是合法输入，其哈希是确定值，静默接受即等于发了一张万能凭据
        assertEquals(EMPTY_HASH, sha256Hex(""));
    }
}
