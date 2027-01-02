package com.zl.d80.common.errors;

import com.zl.d80.common.ResultCode;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * 上代 统一 API 错误契约：错误码分类账 + reasonCode → ResultCode 映射账（任务书「统一 API 错误契约」主面）。
 *
 * <p><b>为什么存在（双账本收口）</b>：API 响应轴用 {@link ResultCode}（25 枚封闭），内部各域另有
 * 七个 reasonCode 家族（共 63 枚，含 Sync 6 枚字符串常量）。此前两账之间没有机读映射，
 * 逃逸通道 {@code Result.fail(Integer, String)} 被硬编码数字滥用（400 与 4001 段冲突实例）。
 * 本册把「每个 reasonCode 恰好对应一个 API 码、每个 API 码恰好有一个错误分类」钉成封闭数据，
 * 由测试守卫逐值核对（漏登即红），运行手册与错误码表直接引用本册，不再维护第二份人肉账。</p>
 *
 * <p><b>分层纪律</b>：本件位于 common 层，键使用 reasonCode 的 {@code code()} 字符串
 * （七家族 code()=name() 同形制），<b>不 import 任何域包枚举</b>——common 反向依赖域包会
 * 破坏架构边界守卫（AB-04 硬边界）；完整性由测试侧按 {@code values()} 实枚举核对。</p>
 *
 * <p><b>映射语义口径</b>：映射是「API 响应收口归类」，不是「内部原因消失」。工具面拒绝仍以
 * reasonCode 为第一账（在册裁决：拒绝响应必须携带 reasonCode，禁只给中文）；API 轴把
 * 权限类拒绝统一收口到唯一 4031，细分保留在响应体 reasonCode 字段与台账中。</p>
 */
public final class ApiErrorCatalog {

    /** 错误分类（封闭）：调用方排障第一分流轴，也是运行手册「谁的问题、找谁」轴。 */
    public enum ErrorClass {
        /** 调用方输入/权限问题，重试无益。 */
        CLIENT,
        /** 本服务内部故障，重试可能无效，需看服务端日志（category 轴）。 */
        SERVER,
        /** 上游依赖（模型/Embedding/DB/工具上游）故障，按策略有限重试。 */
        UPSTREAM,
        /** 超时类：操作结果未知态，禁止盲目重放写语义（对齐工具面 late_completion 纪律）。 */
        TIMEOUT,
        /** 非失败原因码（成功/注记/降级成功形态），不构成错误。 */
        NOT_FAILURE
    }

    /** ResultCode → 分类：全部 26 枚逐值登记，漏一枚即测试红（EnumMap 完备性由测试 values() 核对）。 */
    private static final Map<ResultCode, ErrorClass> CLASS_INDEX = new LinkedHashMap<>();

    /** reasonCode 字符串码 → ResultCode：63 枚逐值登记，双账唯一权威。 */
    private static final Map<String, ResultCode> REASON_INDEX = new TreeMap<>();

    static {
        // ---------- 分类账（26 枚，按码段升序） ----------
        CLASS_INDEX.put(ResultCode.SUCCESS, ErrorClass.NOT_FAILURE);
        CLASS_INDEX.put(ResultCode.APPROVAL_IDEMPOTENT_REPLAY, ErrorClass.NOT_FAILURE);
        CLASS_INDEX.put(ResultCode.PARAM_INVALID, ErrorClass.CLIENT);
        // D80-R1 新增：限流拒绝=调用方频度/并发问题（重试须按 Retry-After 等待），
        // 非本服务故障非上游故障——归 CLIENT 轴，排障分流=“稍后重试”，找服务端无益。
        CLASS_INDEX.put(ResultCode.RATE_LIMITED, ErrorClass.CLIENT);
        CLASS_INDEX.put(ResultCode.EMBEDDING_INPUT_INVALID, ErrorClass.CLIENT);
        CLASS_INDEX.put(ResultCode.APPROVAL_ARGS_INVALID, ErrorClass.CLIENT);
        CLASS_INDEX.put(ResultCode.APPROVAL_FORBIDDEN, ErrorClass.CLIENT);
        CLASS_INDEX.put(ResultCode.DOCUMENT_NOT_FOUND, ErrorClass.CLIENT);
        CLASS_INDEX.put(ResultCode.APPROVAL_DRAFT_NOT_FOUND, ErrorClass.CLIENT);
        CLASS_INDEX.put(ResultCode.DOCUMENT_STATE_CONFLICT, ErrorClass.CLIENT);
        CLASS_INDEX.put(ResultCode.DOCUMENT_DUPLICATE, ErrorClass.CLIENT);
        CLASS_INDEX.put(ResultCode.VECTOR_INDEX_INCOMPATIBLE, ErrorClass.CLIENT);
        CLASS_INDEX.put(ResultCode.VECTOR_INDEX_STATE_CONFLICT, ErrorClass.CLIENT);
        CLASS_INDEX.put(ResultCode.APPROVAL_ALREADY_DECIDED, ErrorClass.CLIENT);
        CLASS_INDEX.put(ResultCode.APPROVAL_TICKET_EXPIRED, ErrorClass.CLIENT);
        CLASS_INDEX.put(ResultCode.APPROVAL_IDEMPOTENCY_CONFLICT, ErrorClass.SERVER);
        CLASS_INDEX.put(ResultCode.DOCUMENT_FILE_INVALID, ErrorClass.CLIENT);
        CLASS_INDEX.put(ResultCode.DOCUMENT_PARSE_FAILED, ErrorClass.SERVER);
        CLASS_INDEX.put(ResultCode.EMBEDDING_RESPONSE_INVALID, ErrorClass.UPSTREAM);
        CLASS_INDEX.put(ResultCode.VECTOR_INDEX_FAILED, ErrorClass.SERVER);
        CLASS_INDEX.put(ResultCode.SYSTEM_ERROR, ErrorClass.SERVER);
        CLASS_INDEX.put(ResultCode.AI_CONFIG_ERROR, ErrorClass.SERVER);
        CLASS_INDEX.put(ResultCode.AI_UNAVAILABLE, ErrorClass.UPSTREAM);
        CLASS_INDEX.put(ResultCode.APPROVAL_AUDIT_UNAVAILABLE, ErrorClass.SERVER);
        CLASS_INDEX.put(ResultCode.DEPENDENCY_UNAVAILABLE, ErrorClass.UPSTREAM);
        CLASS_INDEX.put(ResultCode.UPSTREAM_TIMEOUT, ErrorClass.TIMEOUT);

        // ---------- 映射账（63 枚 = 七家族实扫值全集，E2e 9 / Rag 10 / Rerank 12 / Tool 12 / Experiment 12 / Mainline 2 / Sync 6） ----------
        // E2e 家族（P4 报告面）
        put("E2E_FIXTURE_MISSING", ResultCode.PARAM_INVALID);
        put("E2E_PRECONDITION_BLOCKED", ResultCode.SYSTEM_ERROR);
        put("E2E_ASSERTION_FAILED", ResultCode.SYSTEM_ERROR);
        put("E2E_STORAGE_UNAVAILABLE", ResultCode.DEPENDENCY_UNAVAILABLE);
        put("E2E_AUTH_CODE_UNKNOWN", ResultCode.SYSTEM_ERROR);
        put("E2E_LEAKAGE_DETECTED", ResultCode.APPROVAL_FORBIDDEN);
        put("E2E_SATURATION_NOTED", ResultCode.SUCCESS);
        put("E2E_SEMANTIC_NOT_AUTHORIZED", ResultCode.APPROVAL_FORBIDDEN);
        put("E2E_REPORT_WRITE_FAILED", ResultCode.SYSTEM_ERROR);
        // Rag 家族（生成质量面）
        put("NO_EVIDENCE", ResultCode.SUCCESS);
        put("LOW_RELEVANCE", ResultCode.SUCCESS);
        put("INSUFFICIENT_EVIDENCE", ResultCode.SUCCESS);
        put("MISSING_REQUIRED_CONTEXT", ResultCode.PARAM_INVALID);
        put("EVIDENCE_CONFLICT", ResultCode.SYSTEM_ERROR);
        put("INVALID_CITATION", ResultCode.SYSTEM_ERROR);
        put("UNSUPPORTED_CLAIM", ResultCode.SYSTEM_ERROR);
        put("GENERATION_VALIDATION_FAILED", ResultCode.SYSTEM_ERROR);
        put("CITATION_TARGET_DELETED", ResultCode.DOCUMENT_NOT_FOUND);
        put("FABRICATED_URL", ResultCode.SYSTEM_ERROR);
        // Rerank 家族（重排面）
        put("RERANK_EMPTY_CANDIDATES", ResultCode.SUCCESS);
        put("RERANK_FALLBACK_LOCAL", ResultCode.SUCCESS);
        put("RERANK_CONFIG_INVALID", ResultCode.PARAM_INVALID);
        put("RERANK_KEY_MISSING", ResultCode.AI_CONFIG_ERROR);
        put("RERANK_REMOTE_DISABLED", ResultCode.AI_CONFIG_ERROR);
        put("RERANK_API_FAILED", ResultCode.AI_UNAVAILABLE);
        put("RERANK_API_RETRYABLE_FAILED", ResultCode.AI_UNAVAILABLE);
        put("RERANK_TIMEOUT", ResultCode.UPSTREAM_TIMEOUT);
        put("RERANK_RESULT_COUNT_MISMATCH", ResultCode.EMBEDDING_RESPONSE_INVALID);
        put("RERANK_ID_MISMATCH", ResultCode.EMBEDDING_RESPONSE_INVALID);
        put("RERANK_SCORE_INVALID", ResultCode.EMBEDDING_RESPONSE_INVALID);
        put("RERANK_LEDGER_WRITE_FAILED", ResultCode.SYSTEM_ERROR);
        // Tool 家族（工具执行面；拒绝细分保留在 reasonCode 第一账，API 轴统一收口）
        put("TOOL_OK", ResultCode.SUCCESS);
        put("TOOL_EMPTY", ResultCode.SUCCESS);
        put("TOOL_ARGS_INVALID", ResultCode.PARAM_INVALID);
        put("TOOL_ARGS_UNKNOWN_FIELD", ResultCode.PARAM_INVALID);
        put("TOOL_UNKNOWN", ResultCode.PARAM_INVALID);
        put("TOOL_DENIED_CONTEXT", ResultCode.APPROVAL_FORBIDDEN);
        put("TOOL_DENIED_SCOPE", ResultCode.APPROVAL_FORBIDDEN);
        put("TOOL_DENIED_ROLE", ResultCode.APPROVAL_FORBIDDEN);
        put("TOOL_SIDE_EFFECT_FORBIDDEN", ResultCode.PARAM_INVALID);
        put("TOOL_DATA_UNAVAILABLE", ResultCode.DEPENDENCY_UNAVAILABLE);
        put("TOOL_TIMEOUT", ResultCode.UPSTREAM_TIMEOUT);
        put("TOOL_UPSTREAM_ERROR", ResultCode.AI_UNAVAILABLE);
        // Mainline 家族（工作流主线面）
        put("INTENT_CLASSIFY_FAILED", ResultCode.AI_UNAVAILABLE);
        put("MODEL_TIMEOUT", ResultCode.UPSTREAM_TIMEOUT);
        // Experiment 家族（实验 Runner 面）
        put("CONFIG_INVALID", ResultCode.PARAM_INVALID);
        put("CHUNKING_FAILED", ResultCode.DOCUMENT_PARSE_FAILED);
        put("EMBEDDING_FAILED", ResultCode.AI_UNAVAILABLE);
        put("INDEX_FAILED", ResultCode.VECTOR_INDEX_FAILED);
        put("SEARCH_FAILED", ResultCode.SYSTEM_ERROR);
        put("ID_MAPPING_AMBIGUOUS", ResultCode.PARAM_INVALID);
        put("ZERO_HITS_AFTER_THRESHOLD", ResultCode.SUCCESS);
        put("K_EXCEEDS_INDEXED_CHUNKS", ResultCode.PARAM_INVALID);
        put("REPEAT_RESULT_DIVERGED", ResultCode.SYSTEM_ERROR);
        put("GROUP_ISOLATION_CONFLICT", ResultCode.SYSTEM_ERROR);
        put("RESULT_WRITE_FAILED", ResultCode.SYSTEM_ERROR);
        put("MEASUREMENT_TIMEOUT", ResultCode.UPSTREAM_TIMEOUT);
        // Sync 家族（删除/清理同步闭环，字符串常量家族）
        put("PG_UNREACHABLE", ResultCode.DEPENDENCY_UNAVAILABLE);
        put("PG_DELETE_FAILED", ResultCode.SYSTEM_ERROR);
        put("CONFIRM_MISMATCH", ResultCode.SYSTEM_ERROR);
        put("MARK_FAILED", ResultCode.SYSTEM_ERROR);
        put("SNAPSHOT_MISSING", ResultCode.VECTOR_INDEX_STATE_CONFLICT);
        put("RETRY_EXHAUSTED", ResultCode.DEPENDENCY_UNAVAILABLE);
    }

    private static void put(String reasonCode, ResultCode resultCode) {
        if (REASON_INDEX.put(reasonCode, resultCode) != null) {
            throw new IllegalStateException("reasonCode 重复登记：" + reasonCode);
        }
    }

    /**
     * reasonCode → API 码收口。未登记返回 {@link ResultCode#SYSTEM_ERROR} 并按红处理：
     * 未登记即映射完备性守卫失守，宁可给稳定兜底码，绝不透传未知码。
     */
    public static ResultCode apiCode(String reasonCode) {
        ResultCode mapped = reasonCode == null ? null : REASON_INDEX.get(reasonCode);
        return mapped == null ? ResultCode.SYSTEM_ERROR : mapped;
    }

    /** 分类查询（未登记码按 SERVER 兜底，同上纪律）。 */
    public static ErrorClass classify(ResultCode resultCode) {
        ErrorClass errorClass = CLASS_INDEX.get(resultCode);
        return errorClass == null ? ErrorClass.SERVER : errorClass;
    }

    /** 映射账只读视图（测试守卫与运行手册生成共用，禁调用方修改）。 */
    public static Map<String, ResultCode> reasonIndex() {
        return Collections.unmodifiableMap(REASON_INDEX);
    }

    /** 分类账只读视图。 */
    public static Map<ResultCode, ErrorClass> classIndex() {
        return Collections.unmodifiableMap(CLASS_INDEX);
    }

    /** 映射账枚数（当前实扫 63；测试按家族 values() 实枚举现算核对，本值仅用于自证加载完成）。 */
    public static int reasonCount() {
        return REASON_INDEX.size();
    }

    /** 分类账登记码集合（测试核对 ResultCode.values() 全覆盖）。 */
    public static Set<ResultCode> classifiedCodes() {
        return Collections.unmodifiableSet(CLASS_INDEX.keySet());
    }

    private ApiErrorCatalog() {
    }
}
