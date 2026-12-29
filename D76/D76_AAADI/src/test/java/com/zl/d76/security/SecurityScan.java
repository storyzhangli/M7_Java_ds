package com.zl.d76.security;

import com.zl.d76.architecture.LayerModel;
import com.zl.d76.architecture.LayerModel.JavaUnit;
import org.junit.jupiter.api.Assertions;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * D76 安全族共享扫描件（非用例，不计入 @Test 枚数）。
 *
 * <p>存在的理由是把「端点如何被解析」「门禁判据如何识别」「证据件如何落盘回读」
 * 三件事收敛到一处，供 {@code AccessControlMatrixTest}／
 * {@code SecurityBoundaryRegressionTest}／{@code SecurityDefectRegisterTest} 三族共用，
 * 避免三族各写一套扫描器而产生判定漂移（本仓 §"复用现有机制"纪律）。</p>
 *
 * <p><b>门禁识别必须覆盖三种在册形制</b>（全部实测自当前源码，不是设想）：</p>
 * <ol>
 *   <li>直接调用：方法体内出现 {@code guard.requireAdmin()}／
 *       {@code guard.requireDocumentVisible(...)}／{@code guard.require()}；</li>
 *   <li>私有门禁件调用（本仓主流形制）：控制器注入
 *       {@code ObjectProvider<AccessGuard>}，把判定封在私有方法里，端点只调私有件——
 *       {@code AiSyncController#requireAdminAndAudit}、{@code TableController#requireVisible}、
 *       {@code VectorIndexController#requireAdmin}、
 *       {@code TicketApprovalController#requireAdminOrFail}、
 *       {@code KnowledgeDocumentLifecycleController#requireAdmin}、
 *       {@code PromptTemplateController#requireAdminForWrite}（D76 新增）；
 *       只看方法体字面量会把这类端点误判成「无门禁」，故本件做类内一跳解析；</li>
 *   <li>服务层承载：控制器自身无判据，但注入的 Service 是权限承载件
 *       （由矩阵登记并以「承载件源件仍含判据」双向核验，见 AM-05）。</li>
 * </ol>
 *
 * <p><b>为什么不直接复用 {@code LayerModel} 的分层结论</b>：LayerModel 负责「包→层」与依赖方向，
 * 本件负责「端点→门禁」，两者共用同一份 {@link LayerModel#scanMainSource()} 文件清单
 * （同一口径、同一批文件），因此 main 件数变化会同时反映在两族证据里，不会各算各的。</p>
 */
final class SecurityScan {

    /** 门禁判据种类（封闭集，新增种类必须同时改 AM-05 的矩阵口径）。 */
    enum GuardToken {
        /** 管理员闸（{@code AccessGuard#requireAdmin}）。 */
        ADMIN,
        /** 文档可见域闸（{@code AccessGuard#requireDocumentVisible}）。 */
        DOC,
        /** 身份存在闸（{@code AccessGuard#require}）。 */
        REQ,
        /** 权限范围代数消费（{@code PermissionScope}／{@code scopeFor}）。 */
        SCOPE,
        /** 上下文读取（{@code AuthContextHolder.*}）。 */
        CTX
    }

    /**
     * 一个 HTTP 端点的解析结果。
     *
     * @param controller 控制器简单类名
     * @param file       main 侧相对路径（证据定位用）
     * @param verb       HTTP 方法
     * @param path       完整路径（类级 @RequestMapping 与方法级拼接后的值）
     * @param method     Java 方法名
     * @param tokens     方法体（含一跳私有门禁件解析后）命中的判据
     * @param viaHelper  判据来自哪个类内私有门禁件；直接命中时为空串
     */
    record Endpoint(String controller,
                    String file,
                    String verb,
                    String path,
                    String method,
                    Set<GuardToken> tokens,
                    String viaHelper) {

        /** 矩阵键：{@code VERB path}（唯一，AM-04 以它做封闭集对账）。 */
        String key() {
            return verb + " " + path;
        }

        /** 控制器面是否存在任一判据（含经私有门禁件一跳）。 */
        boolean guardedInController() {
            return !tokens.isEmpty();
        }
    }

    /** 一个方法声明的解析结果（含非端点的私有件）。 */
    private record MethodInfo(String name, Set<GuardToken> tokens, String body) {
    }

    private static final Pattern CONTROLLER_MARK = Pattern.compile("@(?:RestController|Controller)\\b");
    private static final Pattern CLASS_DECL = Pattern.compile("\\bclass\\s+\\w+");
    private static final Pattern CLASS_NAME = Pattern.compile("\\bclass\\s+(\\w+)");
    private static final Pattern CLASS_MAPPING =
            Pattern.compile("@RequestMapping\\(\\s*(?:value\\s*=\\s*)?\"([^\"]*)\"");
    private static final Pattern METHOD_MAPPING = Pattern.compile("@(Get|Post|Put|Delete|Patch)Mapping");
    private static final Pattern SIGNATURE = Pattern.compile(
            "\\b(?:public|protected|private)\\s+(?:static\\s+)?(?:final\\s+)?[\\w<>,\\[\\]\\?\\.\\s]+?\\b(\\w+)\\s*\\(");
    private static final Pattern STRING_LITERAL = Pattern.compile("\"([^\"]*)\"");

    /** main 源件清单（与 LayerModel/AB 族同一批文件，只扫一次）。 */
    private static final List<JavaUnit> MAIN = LayerModel.scanMainSource();

    private SecurityScan() {
    }

    // ------------------------------------------------------------------
    // 扫描
    // ------------------------------------------------------------------

    /** main 侧全部控制器端点（按文件名字典序、文件内声明序）。 */
    static List<Endpoint> endpoints() {
        List<Endpoint> out = new ArrayList<>();
        for (JavaUnit unit : MAIN) {
            String src = unit.source();
            if (!CONTROLLER_MARK.matcher(src).find()) {
                continue;
            }
            Matcher classDecl = CLASS_DECL.matcher(src);
            if (!classDecl.find()) {
                continue;
            }
            int classIndex = classDecl.start();
            String controller = Matcher1(CLASS_NAME.matcher(src), classIndex);

            // 类级前缀：取类声明之前最后一个 @RequestMapping（字段与方法级映射都在其后）
            String base = "";
            Matcher cm = CLASS_MAPPING.matcher(src.substring(0, classIndex));
            while (cm.find()) {
                base = cm.group(1);
            }

            List<MethodInfo> methods = methodsOf(src, classIndex);
            Map<String, Set<GuardToken>> helpers = new LinkedHashMap<>();
            for (MethodInfo m : methods) {
                helpers.putIfAbsent(m.name(), m.tokens());
            }

            Matcher am = METHOD_MAPPING.matcher(src);
            while (am.find()) {
                if (am.start() < classIndex) {
                    continue;
                }
                // 注解参数必须紧跟注解名（只允许空白）——裸 @GetMapping 与 @GetMapping("/x")
                // 形制不同，若直接找下一个 '(' 会把方法签名的参数表误当注解参数（实测踩点：
                // KnowledgeDocumentChunkingController#preview 的 defaultValue="20" 曾被拼进路径）。
                int cursor = am.end();
                while (cursor < src.length()
                        && (src.charAt(cursor) == ' ' || src.charAt(cursor) == '\t'
                        || src.charAt(cursor) == '\n' || src.charAt(cursor) == '\r')) {
                    cursor++;
                }
                String args = "";
                int from = am.end();
                if (cursor < src.length() && src.charAt(cursor) == '(') {
                    int argsClose = matchParen(src, cursor);
                    if (argsClose > cursor) {
                        args = src.substring(cursor + 1, argsClose);
                        from = argsClose + 1;
                    }
                }
                String path = base + Matcher1(STRING_LITERAL.matcher(args), 0);
                Matcher sig = SIGNATURE.matcher(src.substring(from));
                if (!sig.find()) {
                    continue;
                }
                String name = sig.group(1);
                int bodyFrom = from + sig.end();
                String body = braceBody(src, src.indexOf('{', bodyFrom));
                Set<GuardToken> tokens = tokensOf(body);
                String via = "";
                if (tokens.isEmpty()) {
                    for (Map.Entry<String, Set<GuardToken>> e : helpers.entrySet()) {
                        if (e.getKey().equals(name) || e.getValue().isEmpty()) {
                            continue;
                        }
                        if (Pattern.compile("\\b" + Pattern.quote(e.getKey()) + "\\s*\\(").matcher(body).find()) {
                            tokens = e.getValue();
                            via = e.getKey();
                            break;
                        }
                    }
                }
                out.add(new Endpoint(controller, relative(unit), am.group(1).toUpperCase(),
                        path, name, tokens, via));
            }
        }
        return out;
    }

    /** 某 main 类的源码（按简单类名，找不到即抛——禁静默返回空串造成假绿）。 */
    static String sourceOf(String simpleName) {
        for (JavaUnit unit : MAIN) {
            if (unit.simpleName().equals(simpleName)) {
                return unit.source();
            }
        }
        throw new IllegalStateException("main 侧未找到类源件：" + simpleName
                + "（判据必须建立在真实源件上，禁止静默降级）");
    }

    /** main 侧简单类名是否存在（用于「在册承载件是否仍在位」的反向核验）。 */
    static boolean hasClass(String simpleName) {
        for (JavaUnit unit : MAIN) {
            if (unit.simpleName().equals(simpleName)) {
                return true;
            }
        }
        return false;
    }

    /** 类级判据（整文件字面量命中，用于服务层承载件核验）。 */
    static Set<GuardToken> classTokens(String simpleName) {
        return tokensOf(sourceOf(simpleName));
    }

    /** main 侧 .java 枚数（与 AB-01 同口径，矩阵证据回显用）。 */
    static int mainFileCount() {
        return MAIN.size();
    }

    // ------------------------------------------------------------------
    // 证据件
    // ------------------------------------------------------------------

    /** 本轮证据目录（相对模块根，禁绝对路径——与 AB／CL／DA 族同形制）。 */
    static Path evidenceDir() {
        return LayerModel.moduleRoot().resolve("../../docs/evidence/D76/security").normalize();
    }

    /** 批次号：沿用本仓在册环境变量约定（与 AB／CL／DA 族同名）。 */
    static String batchId() {
        String v = System.getenv("D76_BATCH_ID");
        return (v == null || v.isBlank()) ? "unspecified" : v.trim();
    }

    /**
     * 落盘并回读核验：LF、UTF-8 无 BOM、批次回显、写入字节与读回字节全等。
     *
     * <p>回读失败即断言失败——D75 曾出现「自述已产出但盘上无件」，本代所有证据件必须自证落盘。</p>
     */
    static void writeAndReadBack(Path target, String content) throws IOException {
        String lf = content.replace("\r\n", "\n").replace("\r", "\n");
        byte[] bytes = lf.getBytes(StandardCharsets.UTF_8);
        Files.createDirectories(target.getParent());
        Files.write(target, bytes);
        byte[] back = Files.readAllBytes(target);
        String text = new String(back, StandardCharsets.UTF_8);
        Assertions.assertTrue(Arrays.equals(bytes, back), "回读字节与写入不一致：" + target);
        Assertions.assertFalse(text.contains("\r"), "证据件禁止出现 CR：" + target);
        Assertions.assertFalse(back.length >= 3 && (back[0] & 0xFF) == 0xEF
                        && (back[1] & 0xFF) == 0xBB && (back[2] & 0xFF) == 0xBF,
                "证据件禁止出现 BOM：" + target);
        Assertions.assertTrue(text.contains("批次"), "证据件必须回显批次：" + target);
    }

    // ------------------------------------------------------------------
    // 解析内部件
    // ------------------------------------------------------------------

    private static List<MethodInfo> methodsOf(String src, int classIndex) {
        List<MethodInfo> out = new ArrayList<>();
        Matcher sig = SIGNATURE.matcher(src);
        while (sig.find()) {
            if (sig.start() < classIndex) {
                continue;
            }
            int open = src.indexOf('{', sig.end());
            if (open < 0) {
                continue;
            }
            // 抽象/接口声明在下一个分号前没有左花括号
            int semicolon = src.indexOf(';', sig.end());
            if (semicolon >= 0 && semicolon < open) {
                continue;
            }
            String body = braceBody(src, open);
            out.add(new MethodInfo(sig.group(1), tokensOf(body), body));
        }
        return out;
    }

    /** 判据命中集（在给定文本上找字面量，不解析语义——形制与既有守卫件一致）。 */
    private static Set<GuardToken> tokensOf(String text) {
        Set<GuardToken> hits = new LinkedHashSet<>();
        if (text.contains("requireAdmin(")) {
            hits.add(GuardToken.ADMIN);
        }
        if (text.contains("requireDocumentVisible(")) {
            hits.add(GuardToken.DOC);
        }
        if (text.contains(".require()")) {
            hits.add(GuardToken.REQ);
        }
        if (text.contains("PermissionScope") || text.contains("scopeFor(")) {
            hits.add(GuardToken.SCOPE);
        }
        if (text.contains("AuthContextHolder.")) {
            hits.add(GuardToken.CTX);
        }
        return hits;
    }

    private static String Matcher1(Matcher m, int ignore) {
        return m.find() ? m.group(1) : "";
    }

    /** 从开括号位置做配平，返回闭括号下标（未配平返回 -1）。 */
    private static int matchParen(String src, int open) {
        int depth = 0;
        for (int i = open; i < src.length(); i++) {
            char ch = src.charAt(i);
            if (ch == '(') {
                depth++;
            } else if (ch == ')') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return -1;
    }

    /** 从给定左花括号做配平，返回方法体文本（含花括号）。 */
    private static String braceBody(String src, int open) {
        if (open < 0) {
            return "";
        }
        int depth = 0;
        for (int i = open; i < src.length(); i++) {
            char ch = src.charAt(i);
            if (ch == '{') {
                depth++;
            } else if (ch == '}') {
                depth--;
                if (depth == 0) {
                    return src.substring(open, i + 1);
                }
            }
        }
        return src.substring(open);
    }

    private static String relative(JavaUnit unit) {
        String pkg = unit.packageName();
        String root = "com.zl.d76";
        String sub = pkg.startsWith(root + ".") ? pkg.substring(root.length() + 1) : "";
        return sub.isEmpty() ? unit.fileName() : sub + "/" + unit.fileName();
    }
}
