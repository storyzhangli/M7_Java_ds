package com.zl.d78.common;

import com.mysql.cj.jdbc.exceptions.CommunicationsException;
import com.zl.d78.common.errors.ApiErrorCatalog;
import com.zl.d78.common.errors.DegradationCatalog;
import com.zl.d78.e2e.E2eReasonCode;
import com.zl.d78.experiment.ExperimentReasonCode;
import com.zl.d78.config.ModelCallProperties;
import com.zl.d78.model.ModelFailure;
import com.zl.d78.model.ModelFailureClassifier;
import com.zl.d78.rag.model.RagReasonCode;
import com.zl.d78.rerank.RerankController;
import com.zl.d78.rerank.RerankReasonCode;
import com.zl.d78.rerank.RerankSearchRequest;
import com.zl.d78.tool.ToolInvokeService;
import com.zl.d78.tool.ToolSurfaceFixture;
import com.zl.d78.tool.config.ToolBudgetPolicy;
import com.zl.d78.tool.config.ToolRetryPolicy;
import com.zl.d78.workflow.model.MainlineReasonCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PSQLException;
import org.postgresql.util.PSQLState;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.web.client.ResourceAccessException;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeoutException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * FI 故障注入与统一错误契约守卫族（D78 任务书「故障注入验证超时上限、错误码、日志、降级状态和资源释放」）。
 *
 * <p>十二臂分四组：错误契约组（FI-01/02/03/11/12）、超时参数机读组（FI-04/05/10）、
 * 资源释放组（FI-06）、端点收编与降级账组（FI-07/08/09）。全部为默认回归轮必跑臂，
 * 不依赖真实模型 / 真实 PG / 真实上游端口（真链路故障演练证据见
 * docs/evidence/D78/failure-drill-report.md，两账分列在册纪律）。</p>
 */
@DisplayName("FI 统一错误/超时/降级契约守卫（错误码表＋故障注入＋资源释放）")
class UnifiedErrorTimeoutDegradationTest {

    private static final Path MODULE_ROOT = Path.of(System.getProperty("user.dir"));

    // ==================== 错误契约组 ====================

    @Test
    @DisplayName("FI-01 GEH 超时三异常收口：读超时→5041，建连失败→5031，码值封闭不逃逸")
    void gehTimeoutArmsCloseCodes() {
        // 超时分臂不经 failureClassifier，构造传 null 即单元隔离（其余臂不在本用例路径）。
        GlobalExceptionHandler handler = new GlobalExceptionHandler(null);

        Result<Void> socket = handler.handleUpstreamTimeout(new SocketTimeoutException("read timed out"));
        assertEquals(ResultCode.UPSTREAM_TIMEOUT.getCode(), socket.getCode(),
                "SocketTimeoutException 必须收口 5041");

        Result<Void> future = handler.handleUpstreamTimeout(new TimeoutException("budget exhausted"));
        assertEquals(ResultCode.UPSTREAM_TIMEOUT.getCode(), future.getCode(),
                "TimeoutException 必须收口 5041");

        Result<Void> connect = handler.handleUpstreamTimeout(new ConnectException("Connection refused: connect"));
        assertEquals(ResultCode.DEPENDENCY_UNAVAILABLE.getCode(), connect.getCode(),
                "ConnectException 必须收口 5031（请求未达上游，可安全重试轴）");
    }

    @Test
    @DisplayName("FI-02 双账完备性：七家族 63 reasonCode 全映射；ResultCode 全码全分类")
    void catalogCompleteness() {
        // 映射账对家族实枚举逐值核对——新增枚举值漏登映射行即红。
        List<String> missing = new ArrayList<>();
        for (E2eReasonCode code : E2eReasonCode.values()) {
            if (!ApiErrorCatalog.reasonIndex().containsKey(code.code())) {
                missing.add("E2e:" + code.code());
            }
        }
        for (RagReasonCode code : RagReasonCode.values()) {
            // Rag 家族无 code() 访问器（key=name()，其余六家族 code()=name() 同形制）。
            if (!ApiErrorCatalog.reasonIndex().containsKey(code.name())) {
                missing.add("Rag:" + code.name());
            }
        }
        for (RerankReasonCode code : RerankReasonCode.values()) {
            if (!ApiErrorCatalog.reasonIndex().containsKey(code.code())) {
                missing.add("Rerank:" + code.code());
            }
        }
        for (com.zl.d78.tool.ToolReasonCode code : com.zl.d78.tool.ToolReasonCode.values()) {
            if (!ApiErrorCatalog.reasonIndex().containsKey(code.code())) {
                missing.add("Tool:" + code.code());
            }
        }
        for (ExperimentReasonCode code : ExperimentReasonCode.values()) {
            if (!ApiErrorCatalog.reasonIndex().containsKey(code.code())) {
                missing.add("Experiment:" + code.code());
            }
        }
        for (MainlineReasonCode code : MainlineReasonCode.values()) {
            if (!ApiErrorCatalog.reasonIndex().containsKey(code.code())) {
                missing.add("Mainline:" + code.code());
            }
        }
        // Sync 家族是字符串常量形制（非枚举）：反射扫 public static final String 逐常量核对。
        for (Field field : com.zl.d78.knowledge.sync.SyncReasonCode.class.getDeclaredFields()) {
            if (Modifier.isPublic(field.getModifiers()) && field.getType() == String.class) {
                try {
                    String constant = (String) field.get(null);
                    if (!ApiErrorCatalog.reasonIndex().containsKey(constant)) {
                        missing.add("Sync:" + constant);
                    }
                } catch (IllegalAccessException ex) {
                    throw new AssertionError("SyncReasonCode 常量不可读：" + field.getName(), ex);
                }
            }
        }
        assertEquals(List.of(), missing, "reasonCode 漏登映射行（新增即须入册）");

        // 分类账对 ResultCode 实枚举逐值核对——27 枚全分类，漏一枚即红。
        for (ResultCode code : ResultCode.values()) {
            assertNotNull(ApiErrorCatalog.classIndex().get(code), "ResultCode 漏分类：" + code.name());
        }
        assertEquals(ResultCode.values().length, ApiErrorCatalog.classifiedCodes().size(),
                "分类账枚数必须等于 ResultCode 枚数（禁登记不存在的码）");
        // 未登记码兜底纪律：apiCode(null/未知) = SYSTEM_ERROR，不透传未知码。
        assertEquals(ResultCode.SYSTEM_ERROR, ApiErrorCatalog.apiCode("NOT_A_REGISTERED_REASON"));
        assertEquals(ResultCode.SYSTEM_ERROR, ApiErrorCatalog.apiCode(null));
    }

    @Test
    @DisplayName("FI-03 逃逸通道清零：main 源码零 Result.fail(硬编码数字)")
    void noHardcodedFailLiterals() throws IOException {
        Pattern pattern = Pattern.compile("Result\\.fail\\s*\\(\\s*\\d");
        List<String> hits = new ArrayList<>();
        try (var stream = Files.walk(MODULE_ROOT.resolve("src/main/java"))) {
            for (Path p : stream.filter(f -> f.toString().endsWith(".java")).toList()) {
                String text = Files.readString(p, StandardCharsets.UTF_8);
                Matcher m = pattern.matcher(text);
                if (m.find()) {
                    hits.add(MODULE_ROOT.relativize(p) + " -> " + m.group());
                }
            }
        }
        assertEquals(List.of(), hits,
                "Result.fail 首参必须走 ResultCode 枚举取码（.getCode() 派生），禁硬编码字面量");
    }

    @Test
    @DisplayName("FI-11 超时臂响应零泄露：msg 为枚举固定话术，异常文本/主机/端口不进响应")
    void timeoutArmsNeverEchoExceptionText() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler(null);
        String sensitive = "jdbc:mysql://10.1.2.3:3306/ai_db?password=secret failed after 60000ms";
        Result<Void> socket = handler.handleUpstreamTimeout(new SocketTimeoutException(sensitive));
        assertEquals(ResultCode.UPSTREAM_TIMEOUT.getMsg(), socket.getMsg(),
                "响应 msg 必须是枚举固定话术");
        assertFalse(socket.getMsg().contains("jdbc"), "响应禁含 JDBC 串");
        assertFalse(socket.getMsg().contains("10.1.2.3"), "响应禁含主机地址");

        Result<Void> connect = handler.handleUpstreamTimeout(new ConnectException(sensitive));
        assertEquals(ResultCode.DEPENDENCY_UNAVAILABLE.getMsg(), connect.getMsg());
        assertFalse(connect.getMsg().contains("secret"), "响应禁含口令残片");
    }

    @Test
    @DisplayName("FI-12 错误码表码值唯一：5031/5041 入新段，27 枚零重复")
    void resultCodeValuesUnique() {
        Set<Integer> seen = new HashSet<>();
        List<Integer> duplicated = new ArrayList<>();
        for (ResultCode code : ResultCode.values()) {
            if (!seen.add(code.getCode())) {
                duplicated.add(code.getCode());
            }
        }
        assertEquals(List.of(), duplicated, "ResultCode 码值禁重复（双账唯一性）");
        assertEquals(5031, ResultCode.DEPENDENCY_UNAVAILABLE.getCode());
        assertEquals(5041, ResultCode.UPSTREAM_TIMEOUT.getCode());
        // 新码分类轴钉死：5031=UPSTREAM，5041=TIMEOUT（运行手册排障归属轴）。
        assertEquals(ApiErrorCatalog.ErrorClass.UPSTREAM, ApiErrorCatalog.classify(ResultCode.DEPENDENCY_UNAVAILABLE));
        assertEquals(ApiErrorCatalog.ErrorClass.TIMEOUT, ApiErrorCatalog.classify(ResultCode.UPSTREAM_TIMEOUT));
        // 超时类语义映射钉：三家族超时 reasonCode 全收口 5041。
        assertEquals(ResultCode.UPSTREAM_TIMEOUT, ApiErrorCatalog.apiCode("TOOL_TIMEOUT"));
        assertEquals(ResultCode.UPSTREAM_TIMEOUT, ApiErrorCatalog.apiCode("RERANK_TIMEOUT"));
        assertEquals(ResultCode.UPSTREAM_TIMEOUT, ApiErrorCatalog.apiCode("MODEL_TIMEOUT"));
        assertEquals(ResultCode.UPSTREAM_TIMEOUT, ApiErrorCatalog.apiCode("MEASUREMENT_TIMEOUT"));
    }

    // ==================== 超时参数机读组 ====================

    @Test
    @DisplayName("FI-04 DB 环超时上限机读：MySQL/PG url 含驱动口径超时参，Hikari 池超时显式在册")
    void dbUrlTimeoutParametersRegistered() throws IOException {
        String yml = Files.readString(
                MODULE_ROOT.resolve("src/main/resources/application.yml"), StandardCharsets.UTF_8);
        // MySQL 驱动口径＝毫秒：建连 5s、读 60s。
        assertTrue(yml.contains("connectTimeout=5000"), "MySQL url 必须显式 connectTimeout=5000（毫秒口径）");
        assertTrue(yml.contains("socketTimeout=60000"), "MySQL url 必须显式 socketTimeout=60000（毫秒口径）");
        // PG 驱动口径＝秒：建连 5s、读 60s。两处 PG url（默认库与向量库）同参。
        long pgWithTimeout = Pattern.compile("jdbc:postgresql://[^\\s}]*connectTimeout=5&socketTimeout=60")
                .matcher(yml).results().count();
        assertTrue(pgWithTimeout >= 2, "两处 PG url 默认值都必须带 connectTimeout=5&socketTimeout=60（秒口径），实="
                + pgWithTimeout);
        // 池获取超时显式（默认 30s 收紧 5s）。
        assertTrue(yml.contains("connection-timeout: 5000"), "Hikari connection-timeout 必须显式 5000");
    }

    @Test
    @DisplayName("FI-05 装配期预算不等式负向必炸：max-attempts 越界与 n=3 超预算都拒绝装载")
    void budgetInequalityNegativeMustThrow() {
        // 区间负向：max-attempts 合法 1..3，0 与 4 必须炸。
        assertThrows(IllegalStateException.class, () -> ToolRetryPolicy.validate(0, 500, 2000));
        assertThrows(IllegalStateException.class, () -> ToolRetryPolicy.validate(4, 500, 2000));
        // 统一不等式负向：acquire-wait + n×timeout + Σbackoff ≤ chain-budget。
        // 在册默认：250 + 1×3000 = 3250 ≤ 10000 过闸；n=3 时 250+3×3000+backoff(750) 越 10000 必须炸。
        assertThrows(IllegalStateException.class, () -> ToolBudgetPolicy.validate(
                8, 16, 60_000L, 250L, 3000, 3, 500L, 750L, 10_000L));
        // 正向对照：默认 n=1 形态必须过闸（禁把合法配置误杀）。
        ToolBudgetPolicy.validate(8, 16, 60_000L, 250L, 3000, 1, 500L, 750L, 10_000L);
        // fail-closed 默认钉：不重试是冻结默认态。
        assertEquals(1, ToolRetryPolicy.DEFAULT.maxAttempts(), "ToolRetryPolicy.DEFAULT 必须 fail-closed（n=1）");
    }

    @Test
    @DisplayName("FI-10 Embedding 环超时常量钉：connect 5s / request 30s / HTTP 尝试上限 2")
    void embeddingTimeoutConstantsPinned() throws Exception {
        Class<?> type = Class.forName("com.zl.d78.two.BailianEmbeddingModel");
        assertEquals(Duration.ofSeconds(5), staticField(type, "CONNECT_TIMEOUT"),
                "Embedding 建连超时必须钉 5s");
        assertEquals(Duration.ofSeconds(30), staticField(type, "REQUEST_TIMEOUT"),
                "Embedding 请求超时必须钉 30s");
        assertEquals(2, staticField(type, "MAX_HTTP_ATTEMPTS"),
                "Embedding 单次 HTTP 尝试上限必须 2（首次+1 重试，有限恢复）");
    }

    // ==================== 资源释放组 ====================

    @Test
    @DisplayName("FI-06 资源释放：shutdown 挂 @PreDestroy 且执行器真实终止")
    void executorReleasedOnShutdown() throws Exception {
        Method shutdown = ToolInvokeService.class.getMethod("shutdown");
        assertNotNull(shutdown.getAnnotation(jakarta.annotation.PreDestroy.class),
                "shutdown 必须挂 @PreDestroy——容器停止不释放执行器即资源泄漏缺口");

        ToolInvokeService service = ToolSurfaceFixture.of(true).service();
        Field field = ToolInvokeService.class.getDeclaredField("virtualThreads");
        field.setAccessible(true);
        java.util.concurrent.ExecutorService executor =
                (java.util.concurrent.ExecutorService) field.get(service);
        assertFalse(executor.isShutdown(), "运行期执行器不得已关闭");
        service.shutdown();
        assertTrue(executor.isShutdown(), "shutdown 后执行器必须进入关闭态（在途取消、不再收新任务）");
    }

    // ==================== 端点收编与降级账组 ====================

    @Test
    @DisplayName("FI-07 Rerank 端点收编：入参拒绝返 4001（400 字面量已收编进 PARAM_INVALID 段）")
    void rerankControllerUsesContractCode() {
        RerankController controller = new RerankController(null, null, null);
        Result<?> emptyQuery = controller.search(null);
        assertEquals(ResultCode.PARAM_INVALID.getCode(), emptyQuery.getCode(),
                "query 空必须走 4001，禁自造 400");
        RerankSearchRequest topKOob = new RerankSearchRequest("q", 99, 99, null, null);
        assertEquals(ResultCode.PARAM_INVALID.getCode(), controller.search(topKOob).getCode(),
                "topK/topN 越界必须走 4001");
        // msg 保留 reasonCode 第一账（收编 API 码不吞内部原因）。
        assertTrue(emptyQuery.getMsg().contains(RerankReasonCode.RERANK_CONFIG_INVALID.code()),
                "msg 必须保留 reasonCode 字符串（第一账不变）");
    }

    @Test
    @DisplayName("FI-08 降级账机读完备：条目字段非空、稳定键唯一、API 码在册、关联键可解析")
    void degradationCatalogMachineReadable() {
        Set<String> keys = new HashSet<>();
        for (DegradationCatalog entry : DegradationCatalog.values()) {
            assertTrue(keys.add(entry.name() + entry.triggerKey()), "降级账稳定键重复");
            assertNotNull(entry.triggerCondition());
            assertFalse(entry.triggerCondition().isBlank(), "触发条件不得为空：" + entry.name());
            assertFalse(entry.impact().isBlank(), "业务影响不得为空：" + entry.name());
            assertFalse(entry.recovery().isBlank(), "恢复动作不得为空：" + entry.name());
            assertFalse(entry.faultAxis().isBlank(), "故障域轴不得为空：" + entry.name());
            // API 码必须是已分类的在册 ResultCode。
            assertNotNull(ApiErrorCatalog.classIndex().get(entry.apiCode()),
                    "降级账 API 码未入分类账：" + entry.name());
            // 关联键可解析：either reasonCode 在册映射，or 在册"无对应 reasonCode"的专有键。
            // 专有键判据（D78 G-3 收口对象）：hybrid 向量臂降级是 catch-continue+log 形制、
            // 审批审计是不可用回滚态——两域均无既有 reasonCode 可挂，降级账即其唯一机读权威；
            // 新增专有键必须同此判据并在运行手册说明，禁变相绕过映射核对。
            if (!"AUDIT_UNAVAILABLE".equals(entry.triggerKey())
                    && !"search.vectorArm".equals(entry.triggerKey())) {
                assertTrue(ApiErrorCatalog.reasonIndex().containsKey(entry.triggerKey()),
                        "降级账关联键在映射账不可解析：" + entry.triggerKey());
            }
            assertSame(DegradationCatalog.find(entry.triggerKey()), entry,
                    "find 反查必须回到同一条目（机读索引自洽）");
        }
        // 在册降级面全数在账（八条：检索/重排/Embedding/模型/工具/同步/索引/审批）。
        assertEquals(8, DegradationCatalog.values().length, "降级账当前在册 8 条，增删须随实扫同步");
    }

    @Test
    @DisplayName("FI-09 模型环分类器超时臂：SocketTimeout 经分类器给出非空分类与收口码")
    void modelClassifierHandlesTimeout() {
        ModelFailureClassifier classifier = new ModelFailureClassifier(new ModelCallProperties());
        ModelFailure failure = classifier.classify(new SocketTimeoutException("Read timed out"));
        assertNotNull(failure, "超时异常必须可分类（禁 null 逃逸进兜底臂丢分类轴）");
        assertNotNull(failure.category());
        assertNotNull(classifier.resultCode(new SocketTimeoutException("Read timed out")),
                "超时异常必须给出收口 ResultCode");
        assertNotNull(classifier.classify(new ConnectException("Connection refused")).category(),
                "建连失败必须可分类");
    }

    // ==================== R2 整改组：超时包装形态分类（P1-01/02/03） ====================

    @Test
    @DisplayName("FI-13 建连契约字面量收口：SocketTimeout(Connect timed out)→5031，其余 message 保守→5041")
    void socketTimeoutConnectLiteralIsDependencyUnavailable() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler(null);
        // JDK Socket.connect 契约字面量：建连阶段超时（真实 MySQL/PG 黑洞演练 T-01/T-03 实测形）。
        Result<Void> connectLiteral = handler.handleUpstreamTimeout(new SocketTimeoutException("Connect timed out"));
        assertEquals(ResultCode.DEPENDENCY_UNAVAILABLE.getCode(), connectLiteral.getCode(),
                "建连阶段 SocketTimeout 必须归 5031，不得沿用读取相 5041");
        assertEquals(ResultCode.DEPENDENCY_UNAVAILABLE.getMsg(), connectLiteral.getMsg());
        // 读取契约字面量与未知变体均落 5041（结果未知保守轴，FI-11 同形）。
        assertEquals(ResultCode.UPSTREAM_TIMEOUT.getCode(),
                handler.handleUpstreamTimeout(new SocketTimeoutException("Read timed out")).getCode());
        assertEquals(ResultCode.UPSTREAM_TIMEOUT.getCode(),
                handler.handleUpstreamTimeout(new SocketTimeoutException("vendor custom wording")).getCode(),
                "message 不可判相的 SocketTimeout 必须保守归 5041（禁按文本猜建连）");
    }

    @Test
    @DisplayName("FI-14 MySQL 驱动实际包装形：CommunicationsException←connect/read SocketTimeout→5031/5041")
    void mysqlDriverRealWrapShape() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler(null);
        // 真形制=演练 T-01/T-02：CommunicationsException 外层（extends SQLRecoverableException），
        // 阶段信号在链内 SocketTimeout message。
        Result<Void> connectArm = handler.handleUpstreamTimeout(new CommunicationsException(
                "Communications link failure\n\nThe last packet sent successfully to the server was 0 milliseconds ago.",
                new SocketTimeoutException("Connect timed out")));
        assertEquals(ResultCode.DEPENDENCY_UNAVAILABLE.getCode(), connectArm.getCode(),
                "真驱动建连超时禁误归 5041（P1-01 缺陷钉）");
        assertFalse(connectArm.getMsg().contains("Communications"), "响应禁回显驱动原文");

        Result<Void> readArm = handler.handleUpstreamTimeout(new CommunicationsException(
                "Communications link failure",
                new SocketTimeoutException("Read timed out")));
        assertEquals(ResultCode.UPSTREAM_TIMEOUT.getCode(), readArm.getCode());
        // 驱动建连超时的另一路 JDK 形：CommunicationsException←ConnectException。
        assertEquals(ResultCode.DEPENDENCY_UNAVAILABLE.getCode(),
                handler.handleUpstreamTimeout(new CommunicationsException(
                        "Communications link failure",
                        new ConnectException("Connection refused: connect"))).getCode());
    }

    @Test
    @DisplayName("FI-15 PG 驱动实际包装形：PSQLException←connect/read→5031/5041，无链 SQL 错→5000")
    void postgresDriverRealWrapShape() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler(null);
        Result<Void> connectArm = handler.handleUpstreamTimeout(new PSQLException(
                "The connection to host 192.168.200.153 port 5432 could not be established.",
                PSQLState.CONNECTION_UNABLE_TO_CONNECT,
                new SocketTimeoutException("Connect timed out")));
        assertEquals(ResultCode.DEPENDENCY_UNAVAILABLE.getCode(), connectArm.getCode());
        assertFalse(connectArm.getMsg().contains("192.168.200.153"), "响应禁含 PG 主机地址");

        Result<Void> readArm = handler.handleUpstreamTimeout(new PSQLException(
                "An I/O error occurred while sending to the backend.",
                PSQLState.COMMUNICATION_ERROR,
                new SocketTimeoutException("Read timed out")));
        assertEquals(ResultCode.UPSTREAM_TIMEOUT.getCode(), readArm.getCode());
    }

    @Test
    @DisplayName("FI-16 连接池耗尽两形：SQLTransientConnection/CannotGetJdbc→5031，禁误判读超时，零泄露")
    void poolExhaustionClosesToDependencyUnavailable() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler(null);
        // HikariCP 取连接超时真形（message 为 Hikari 源码级固定契约串，判相只用类型）。
        SQLTransientConnectionException poolTimeout = new SQLTransientConnectionException(
                "HikariPool-1 - Connection is not available, request timed out after 5000ms "
                        + "(total=1, active=1, idle=0, waiting=2).", "08001");
        Result<Void> raw = handler.handleUpstreamTimeout(poolTimeout);
        assertEquals(ResultCode.DEPENDENCY_UNAVAILABLE.getCode(), raw.getCode(),
                "池耗尽=请求未达 DB，可安全重试轴，禁落 5041 结果未知态");
        assertFalse(raw.getMsg().contains("HikariPool"), "响应禁含池名与配额明细");
        // Spring JDBC 包装形（MyBatis/JdbcTemplate 链路实际外层的常见形态）。
        Result<Void> wrapped = handler.handleUpstreamTimeout(new CannotGetJdbcConnectionException(
                "Failed to obtain JDBC Connection; nested exception is "
                        + "java.sql.SQLException: A connection could not be returned within the blockingTimeout",
                poolTimeout));
        assertEquals(ResultCode.DEPENDENCY_UNAVAILABLE.getCode(), wrapped.getCode());
        assertFalse(wrapped.getMsg().contains("blockingTimeout"), "响应禁回显 Spring 包装原文");
        // 定相函数对池形钉死。
        assertEquals(GlobalExceptionHandler.UpstreamPhase.CONNECT,
                GlobalExceptionHandler.classifyUpstreamPhase(poolTimeout));
    }

    @Test
    @DisplayName("FI-17 多层 cause 与环链防挂：三层链判相正确，自环链限深终止")
    void multiLayerChainAndCycleGuard() {
        // 三层包装：CannotGetJdbc ← SQLException ← SocketTimeout(Connect timed out)。
        SQLException middle = new SQLException(
                "Communications link failure on jdbc:mysql://hidden-host:3306/ai_db", "08S01",
                new SocketTimeoutException("Connect timed out"));
        CannotGetJdbcConnectionException outer = new CannotGetJdbcConnectionException("outer wrap", middle);
        // 外层 CannotGetJdbc 先到先判 → CONNECT（即使内层同有建连信号，结论一致）。
        assertEquals(GlobalExceptionHandler.UpstreamPhase.CONNECT,
                GlobalExceptionHandler.classifyUpstreamPhase(outer));
        // 去掉外层建连类型信号后，链内建连字面量仍须被遍历命中。
        assertEquals(GlobalExceptionHandler.UpstreamPhase.CONNECT,
                GlobalExceptionHandler.classifyUpstreamPhase(middle));
        // 恶意自环链：a←b←a，遍历必须靠防环/限深终止而非栈爆或死循环。
        Throwable a = new RuntimeException("cycle-a");
        Throwable b = new RuntimeException("cycle-b");
        a.initCause(b);
        b.initCause(a);
        assertEquals(GlobalExceptionHandler.UpstreamPhase.NONE,
                GlobalExceptionHandler.classifyUpstreamPhase(a), "自环链必须安全终止于 NONE");
    }

    @Test
    @DisplayName("FI-18 未知形态安全兜底：无链 SQL 错→5000 固定话术，禁误报超时/泄露原文")
    void unknownSqlFallsBackWithoutTimeoutMislabel() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler(null);
        // 纯语法错误形：不是超时也不是建连，不得被扩型后的网络臂误收编为 5031/5041。
        SQLException syntax = new SQLException(
                "You have an error in your SQL syntax near 'SELEC * FROM one_admin_user'", "42000", 1064);
        Result<Void> result = handler.handleUpstreamTimeout(syntax);
        assertEquals(ResultCode.SYSTEM_ERROR.getCode(), result.getCode(),
                "无法归相的 SQL 异常兜底 5000，不得冒充超时码");
        assertEquals(ResultCode.SYSTEM_ERROR.getMsg(), result.getMsg());
        assertFalse(result.getMsg().contains("SQL"), "响应禁回显 SQL 片段");
        // 空链非网络异常：定相 NONE（该形实际不会进本臂类型，钉函数语义防误扩）。
        assertEquals(GlobalExceptionHandler.UpstreamPhase.NONE,
                GlobalExceptionHandler.classifyUpstreamPhase(new RuntimeException("plain")));
        assertEquals(GlobalExceptionHandler.UpstreamPhase.NONE,
                GlobalExceptionHandler.classifyUpstreamPhase(new IllegalStateException("no-cause-unknown")));
    }

    @Test
    @DisplayName("FI-19 HTTP 客户端包装形定相：ResourceAccessException 按链内信号判 CONNECT/READ")
    void resourceAccessWrapPhases() {
        // 模型 HTTP 环的收口码走既有 5002 专有条臂（在册），本臂只钉定相函数对包装链的语义，
        // 防后续把网络收编误接到 HTTP 形态上。
        assertEquals(GlobalExceptionHandler.UpstreamPhase.CONNECT,
                GlobalExceptionHandler.classifyUpstreamPhase(new ResourceAccessException(
                        "I/O error on POST request for \"https://hidden.example/api\": Connection refused",
                        new ConnectException("Connection refused"))));
        assertEquals(GlobalExceptionHandler.UpstreamPhase.READ,
                GlobalExceptionHandler.classifyUpstreamPhase(new ResourceAccessException(
                        "I/O error on POST request: Read timed out",
                        new SocketTimeoutException("Read timed out"))));
        // JDK HttpClient 超时族（HttpConnectTimeoutException/HttpTimeoutException）构造器为
        // package-private，测试不可直构（分类器同约束）；其语义由继承轴覆盖：两者均为
        // TimeoutException 子类，connect 形判 CONNECT 依赖定相器中 HttpConnectTimeoutException
        // 检查先于通用 TimeoutException 分支的源码排序（走查在册；本模块 DB 环不直发 HTTP）。
        assertEquals(GlobalExceptionHandler.UpstreamPhase.CONNECT,
                GlobalExceptionHandler.classifyUpstreamPhase(new NoRouteToHostException("no route")));
        // 读取字面量无链：只成立 READ 相（建连判定不外溢到任意 IOException）。
        assertEquals(GlobalExceptionHandler.UpstreamPhase.READ,
                GlobalExceptionHandler.classifyUpstreamPhase(new SocketTimeoutException("Read timed out")));
    }

    @Test
    @DisplayName("FI-20 定相器封闭性：链上建连优先于读取、深度上限常量在册、扩型臂不吞他臂")
    void phaseClassifierClosure() {
        // 同链双信号：ConnectException 在外层先命中。
        Throwable chain = new java.sql.SQLException("transient", "08001",
                new ConnectException("Connection reset"));
        assertEquals(GlobalExceptionHandler.UpstreamPhase.CONNECT,
                GlobalExceptionHandler.classifyUpstreamPhase(chain));
        // 读取信号在前、建连信号在后：遍历继续找建连，最终 CONNECT（建连轴=可安全重试，优先取证）。
        Throwable readThenConnect = new SocketTimeoutException("Read timed out");
        readThenConnect.initCause(new ConnectException("refused"));
        assertEquals(GlobalExceptionHandler.UpstreamPhase.CONNECT,
                GlobalExceptionHandler.classifyUpstreamPhase(readThenConnect));
        // 超时预算族：TimeoutException 直入→READ（既有 FI-01 码轴之外的定相钉）。
        assertEquals(GlobalExceptionHandler.UpstreamPhase.READ,
                GlobalExceptionHandler.classifyUpstreamPhase(new TimeoutException("budget")));
    }

    // ==================== 工具方法 ====================

    private static Object staticField(Class<?> type, String name) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }

    private static void assertSame(Object expected, Object actual, String message) {
        org.junit.jupiter.api.Assertions.assertSame(expected, actual, message);
    }
}
