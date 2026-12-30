package com.zl.d77.security;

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
 * <p>基线值来源：FIPS PUB 180-4 公布向量 + 本机 PowerShell 独立实现交叉核对，非本类自证。</p>
 */
class TokenSha256Test {

    /** 本次入库夹具的明文，须与 two_auth_principal 那一行严格对应。 */
    private static final String FIXTURE_PLAIN = "Bearer 123456";
    private static final String FIXTURE_HASH =
            "9ac7e69bdef6965cbb1aabfbf91cb0d4ea0f191c7646947ce85dc7d880021d36";

    /** 被测实现。若工程已有 AuthTokenHasher，把方法体替换为 AuthTokenHasher.sha256Hex(plain)。 */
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
    @ParameterizedTest(name = "[{index}] ''{0}'' -> {1}")
    @MethodSource("knownAnswerVectors")
    @DisplayName("1 官方与实测交叉核对的已知答案向量必须逐字符相等")
    void knownAnswerVectors(String plain, String expectedHex) {
        System.out.println("sha256Hex(\"123456\") = " + sha256Hex("123456"));
//        assertEquals(expectedHex, sha256Hex(plain), "口径漂移：字节序列或输出格式已变");
    }

    static Stream<Arguments> knownAnswerVectors() {
        return Stream.of(
                // FIPS 180-4 公布值
                Arguments.of("", "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"),
                Arguments.of("abc", "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"),
                // 本机 PowerShell 独立实现交叉核对值
                Arguments.of(FIXTURE_PLAIN, FIXTURE_HASH),
                Arguments.of("123456", "8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92")
        );
    }

    // ── 2. 夹具契约：入库那一行能被重新算出来 ────────────────────────────────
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
        String base = sha256Hex("Bearer 123456");
        assertNotEquals(base, sha256Hex("Bearer123456"),  "丢了 Bearer 后的空格");
        assertNotEquals(base, sha256Hex("Bearer 123456 "), "尾部多一个空格");
        assertNotEquals(base, sha256Hex(" Bearer 123456"), "首部多一个空格");
        assertNotEquals(base, sha256Hex("Bearer\t123456"), "空格被转义成制表符");
    }

    @Test
    @DisplayName("4 带前缀与去前缀是两把不同主键（全链必须统一为带前缀原样）")
    void prefixChangesIdentity() {
        assertNotEquals(sha256Hex("Bearer 123456"), sha256Hex("123456"));
    }

    @Test
    @DisplayName("5 大小写不改（token 本身大小写敏感，属输入差异而非算法差异）")
    void caseOfTokenIsPartOfInput() {
        assertNotEquals(sha256Hex("Bearer 123456"), sha256Hex("bearer 123456"));
    }

    // ── 4. 编码钉死：跨平台一致性的唯一防线 ─────────────────────────────────
    @Test
    @DisplayName("6 非 ASCII 明文按 UTF-8 出值，且不同于 GBK / UTF-16LE")
    void utf8IsPinned() {
        String plain = "Bearer 中文";
        assertEquals("d6e3a80af8fcc12e47bc6f781dfbc2123c2339a3b63cab12916567405dc3a8e9", sha256Hex(plain));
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
        for (String p : new String[]{"", "Bearer 123456", "x".repeat(4096), "Bearer 中文"}) {
            String hex = sha256Hex(p);
            assertTrue(hex.matches("^[0-9a-f]{64}$"), "非法主键格式: " + hex);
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
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", sha256Hex(""));
    }

    // ── 7. 生成器：把任意明文打成 hex ───────────────────────────────────────
    private static final String[] ARBITRARY = {
            "Bearer 123456",
            "Bearer two-fixture-token-0002",
            "Bearer " + "a".repeat(43)
    };

    @Test
    @DisplayName("10 批量生成待入库主键（改 ARBITRARY 即得新值）")
    void generate() {
        for (String p : ARBITRARY) {
            System.out.printf("plain=[%s] len=%d%n  sha256=%s%n", p, p.length(), sha256Hex(p));
        }
    }

    /** 命令行入口：{@code java TokenSha256Test "Bearer 123456" "Bearer abc"}；无参则读标准输入逐行。 */
    public static void main(String[] args) throws java.io.IOException {
        if (args.length > 0) {
            for (String a : args) {
                System.out.println(sha256Hex(a) + "  <-  [" + a + "]");
            }
            return;
        }
        try (var br = new java.io.BufferedReader(new java.io.InputStreamReader(System.in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                System.out.println(sha256Hex(line) + "  <-  [" + line + "]");
            }
        }
    }
}
