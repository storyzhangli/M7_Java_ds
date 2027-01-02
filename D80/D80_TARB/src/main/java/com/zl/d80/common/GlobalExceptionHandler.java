package com.zl.d80.common;

import com.zl.d80.common.AiConfigurationException;
import com.zl.d80.common.Result;
import com.zl.d80.common.ResultCode;
import com.zl.d80.knowledge.document.KnowledgeDocumentException;
import com.zl.d80.knowledge.embedding.EmbeddingException;
import com.zl.d80.knowledge.vectorindex.VectorIndexException;
import com.zl.d80.model.ModelFailure;
import com.zl.d80.model.ModelFailureClassifier;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.ai.retry.TransientAiException;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

import java.io.IOException;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketTimeoutException;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeoutException;

/**
 * 全局异常处理器。
 *
 * <p>将各类异常归一为统一 {@link Result} 结构（HTTP 状态保持 200，业务结果通过 code 区分）。
 * 对外响应<b>只包含固定/安全提示，绝不回显异常堆栈、上游原始报文、请求头或 API Key</b>；
 * 详细诊断信息仅写入服务端日志。</p>
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    private final ModelFailureClassifier failureClassifier;

    public GlobalExceptionHandler(ModelFailureClassifier failureClassifier) {
        this.failureClassifier = failureClassifier;
    }

    /** 知识文档业务错误：使用稳定业务码和已清洗的用户提示。 */
    @ExceptionHandler(KnowledgeDocumentException.class)
    public Result<Void> handleKnowledgeDocument(KnowledgeDocumentException ex) {
        log.warn("知识文档处理失败，code={}，异常类型={}",
                ex.getResultCode().name(), ex.getClass().getSimpleName());
        return Result.fail(ex.getResultCode().getCode(), ex.getMessage());
    }

    /** Embedding 输入、响应和索引兼容性错误。 */
    @ExceptionHandler(EmbeddingException.class)
    public Result<Void> handleEmbedding(EmbeddingException ex) {
        log.warn("Embedding 处理失败，code={}，异常类型={}",
                ex.getResultCode().name(), ex.getClass().getSimpleName());
        return Result.fail(ex.getResultCode().getCode(), ex.getMessage());
    }

    /** 向量索引任务失败（写入/核对/状态冲突），已记录可恢复状态。 */
    @ExceptionHandler(VectorIndexException.class)
    public Result<Void> handleVectorIndex(VectorIndexException ex) {
        log.warn("向量索引处理失败，code={}，errorCode={}",
                ex.getResultCode().name(), ex.getErrorCode());
        return Result.fail(ex.getResultCode().getCode(), ex.getMessage());
    }

    /** Servlet Multipart 在进入 Controller 前拒绝超限请求。 */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public Result<Void> handleMaxUploadSize(MaxUploadSizeExceededException ex) {
        log.warn("上传文件超过容器限制，异常类型={}", ex.getClass().getSimpleName());
        return Result.fail(ResultCode.DOCUMENT_FILE_INVALID.getCode(),
                "上传文件超过服务端大小限制");
    }

    /** Multipart 帧、请求解析等容器级错误，不向客户端回显内部信息。 */
    @ExceptionHandler(MultipartException.class)
    public Result<Void> handleMultipart(MultipartException ex) {
        log.warn("Multipart 请求处理失败，异常类型={}", ex.getClass().getSimpleName());
        return Result.fail(ResultCode.DOCUMENT_FILE_INVALID.getCode(),
                "上传文件请求格式不合法");
    }

    /**
     * Bean Validation 注解校验失败（@NotBlank / @Size 等）。
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleMethodArgumentNotValid(MethodArgumentNotValidException ex) {
        String detail = ex.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(FieldError::getDefaultMessage)
                .orElse(ResultCode.PARAM_INVALID.getMsg());
        log.warn("参数校验失败: {}", detail);
        return Result.fail(ResultCode.PARAM_INVALID.getCode(), detail);
    }

    /**
     * 约束违反、请求体不可读/缺失、以及业务层主动抛出的非法参数（如可配置长度上限）。
     */
    @ExceptionHandler({
            ConstraintViolationException.class,
            HttpMessageNotReadableException.class,
            IllegalArgumentException.class
    })
    public Result<Void> handleBadRequest(Exception ex) {
        String detail;
        if (ex instanceof IllegalArgumentException && ex.getMessage() != null) {
            detail = ex.getMessage();
        } else if (ex instanceof ConstraintViolationException && ex.getMessage() != null) {
            detail = ex.getMessage();
        } else {
            detail = "请求体缺失或格式非法，需要 JSON 报文且包含 message 字段";
        }
        log.warn("请求参数异常: {}", detail);
        return Result.fail(ResultCode.PARAM_INVALID.getCode(), detail);
    }

    /**
     * D80 舱壁并发拒绝：模型/SSE 并发许可在等待预算内不可用。
     * 统一 code=4291 + Retry-After 头（HTTP 200 契约沿袭全局形制）；
     * 只回层名与固定文案，不回显许可数、请求内容或身份（输出边界 D77 沿袭）。
     */
    @ExceptionHandler(com.zl.d80.ratelimit.RateRejectedException.class)
    public Result<Void> handleRateRejected(com.zl.d80.ratelimit.RateRejectedException ex,
                                           HttpServletResponse response) {
        // 指标唯一账在决策抛点（filter/controller/service——D80-R1 全层 allow/reject/overflow
        // 均在抛点计）；此处不再重复 count——否则一次拒绝记两笔（full-01 AB 互指对暴露
        // 本重复：common→ops 边即此行）
        log.warn("资源边界拒绝：layer={}，retryAfterSeconds={}", ex.layer(), ex.retryAfterSeconds());
        response.setHeader("Retry-After", String.valueOf(ex.retryAfterSeconds()));
        // 层级定位走响应头（观测/诊断轴）；响应体维持固定安全消息，不带内部细节
        response.setHeader("X-Rate-Layer", ex.layer());
        return Result.fail(ResultCode.RATE_LIMITED);
    }

    /**
     * 数据库完整性冲突（如 template_id 唯一约束在并发创建时兜底）。
    /**
     * 数据库完整性冲突（如 template_id 唯一约束在并发创建时兜底）。
     * 对外只给稳定业务提示，SQL 状态与约束名仅写服务端日志，不回显数据库细节。
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public Result<Void> handleDataIntegrity(DataIntegrityViolationException ex) {
        log.warn("数据库完整性约束冲突，异常类型: {}", ex.getClass().getSimpleName());
        return Result.fail(ResultCode.PARAM_INVALID.getCode(), "数据冲突或唯一约束校验失败，请检查业务标识是否重复");
    }

    /**
     * 真实模式下密钥缺失/占位等配置问题，调用前拦截，未产生外部请求。
     */
    @ExceptionHandler(AiConfigurationException.class)
    public Result<Void> handleAiConfiguration(AiConfigurationException ex) {
        ModelFailure failure = failureClassifier.classify(ex);
        log.error("AI 配置校验失败，category={}", failure.category());
        return Result.fail(failureClassifier.resultCode(ex));
    }

    /**
     * Spring AI 不可重试异常：上游 4xx（含 401 鉴权失败、参数错误）。
     * 仅记录异常类型，不记录可能含上游报文的 message，更不记录请求头。
     */
    @ExceptionHandler(NonTransientAiException.class)
    public Result<Void> handleNonTransient(NonTransientAiException ex) {
        ModelFailure failure = failureClassifier.classify(ex);
        log.error("AI 客户端/鉴权异常，category={}，status={}",
                failure.category(), failure.httpStatus());
        return Result.fail(failureClassifier.resultCode(ex));
    }

    /**
     * Spring AI 可重试异常：上游 5xx/超时/限流且重试耗尽。
     */
    @ExceptionHandler(TransientAiException.class)
    public Result<Void> handleTransient(TransientAiException ex) {
        ModelFailure failure = failureClassifier.classify(ex);
        log.error("AI 服务端临时异常且重试结束，category={}，status={}",
                failure.category(), failure.httpStatus());
        return Result.fail(failureClassifier.resultCode(ex));
    }

    /**
     * RestClient 网络层异常由统一分类器判断是建连、安全读取超时还是其他 I/O。
     */
    @ExceptionHandler(ResourceAccessException.class)
    public Result<Void> handleResourceAccess(ResourceAccessException ex) {
        ModelFailure failure = failureClassifier.classify(ex);
        log.error("AI HTTP 调用异常，category={}", failure.category());
        return Result.fail(failureClassifier.resultCode(ex));
    }

    /**
     * SSE 客户端断开后，Servlet 输出流写失败会以 IOException 进入异常分发。
     * 响应已提交时不能再次序列化统一 JSON；静默收尾避免把正常断流误报为系统异常。
     */
    @ExceptionHandler(IOException.class)
    public Object handleServletIo(IOException ex, HttpServletResponse response) {
        log.info("Servlet 响应流已关闭，停止写出，异常类型={}", ex.getClass().getSimpleName());
        return response.isCommitted() ? null : Result.fail(ResultCode.SYSTEM_ERROR);
    }

    /**
     * 上代1 整改轮 P1-01/P1-03：网络与数据库访问异常的统一分类臂（R2 收编）。
     *
     * <p>口径：建连阶段不再按最外层异常类型判定——真实 JDBC 驱动的建连超时呈包装形态
     * （MySQL {@code CommunicationsException} ← {@code SocketTimeoutException: Connect timed out}），
     * 连接池耗尽呈 {@code SQLTransientConnectionException} / Spring
     * {@code CannotGetJdbcConnectionException}，一律经 cause 链限深遍历定相。
     * 建连失败 / 建连超时 / 取不到连接（请求未达上游，可安全重试）→
     * {@code DEPENDENCY_UNAVAILABLE}（5031）；读取超时 / 执行预算耗尽（结果未知，禁盲目重放）→
     * {@code UPSTREAM_TIMEOUT}（5041）；{@code SocketTimeoutException} 携带 JDK
     * connect 契约字面量之外的 message 时不猜阶段，保守按读取相归 5041；
     * JDBC / Spring 数据访问异常无法归出任何网络阶段（如纯 SQL 错误）→ 兜底
     * {@code SYSTEM_ERROR}（5000），不误报超时、不吞语义。响应体只用固定话术，
     * 异常 message、连接串、SQL 一律不进响应；异常类型与分类只进服务端日志。
     * Spring 按最近类型匹配：DataIntegrityViolation 等专有条臂不受扩型影响；
     * SSE 断流臂只接本臂之外的 IOException。</p>
     */
    @ExceptionHandler({SocketTimeoutException.class, TimeoutException.class, ConnectException.class,
            SQLException.class, DataAccessException.class})
    public Result<Void> handleUpstreamTimeout(Exception ex) {
        UpstreamPhase phase = classifyUpstreamPhase(ex);
        log.error("上游网络/数据访问异常收口，异常类型={}，classification={}",
                ex.getClass().getSimpleName(), phase.token());
        return switch (phase) {
            case CONNECT -> Result.fail(ResultCode.DEPENDENCY_UNAVAILABLE);
            case READ -> Result.fail(ResultCode.UPSTREAM_TIMEOUT);
            case NONE -> Result.fail(ResultCode.SYSTEM_ERROR);
        };
    }

    /** 上游阶段语义（GEH 内部判定轴，不进对外契约）。 */
    enum UpstreamPhase {
        CONNECT("connect"), READ("timeout"), NONE("unattributed");

        private final String token;

        UpstreamPhase(String token) {
            this.token = token;
        }

        String token() {
            return token;
        }
    }

    /** cause 链遍历限深（防御恶意/自引用异常链，正常 JDBC 包装深度远小于此）。 */
    private static final int MAX_CAUSE_DEPTH = 16;

    /**
     * cause 链限深 + 防环遍历定相：建连契约信号命中即 CONNECT（先到先判，外层包装语义
     * 优先于内层）；读取信号记相继续找建连信号；两者皆无 → NONE。建连识别只用类型级
     * 契约（连接异常族、{@code CannotGetJdbcConnectionException}、
     * {@code SQLTransientConnectionException}）与 JDK {@code Socket.connect} 的契约字面量
     * "Connect timed out"，其余 message 不做文本猜测。
     */
    static UpstreamPhase classifyUpstreamPhase(Throwable ex) {
        boolean readHit = false;
        Set<Throwable> seen = new HashSet<>();
        Throwable current = ex;
        for (int depth = 0; current != null && depth < MAX_CAUSE_DEPTH && seen.add(current); depth++) {
            if (current instanceof ConnectException
                    || current instanceof NoRouteToHostException
                    || current instanceof HttpConnectTimeoutException
                    || current instanceof io.netty.channel.ConnectTimeoutException
                    || current instanceof CannotGetJdbcConnectionException
                    || current instanceof java.sql.SQLTransientConnectionException) {
                return UpstreamPhase.CONNECT;
            }
            if (current instanceof SocketTimeoutException socketTimeout) {
                String message = socketTimeout.getMessage();
                if ("Connect timed out".equals(message)) {
                    return UpstreamPhase.CONNECT;
                }
                readHit = true;
            } else if (current instanceof TimeoutException
                    || current instanceof HttpTimeoutException
                    || current instanceof io.netty.handler.timeout.ReadTimeoutException) {
                readHit = true;
            }
            current = current.getCause();
        }
        return readHit ? UpstreamPhase.READ : UpstreamPhase.NONE;
    }

    /**
     * 兜底异常：完整堆栈仅写入服务端日志，对外返回通用提示。
     */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleUnexpected(Exception ex) {
        ModelFailure failure = failureClassifier.classify(ex);
        log.error("未预期的系统异常，category={}", failure.category(), ex);
        return Result.fail(failureClassifier.resultCode(ex));
    }
}
