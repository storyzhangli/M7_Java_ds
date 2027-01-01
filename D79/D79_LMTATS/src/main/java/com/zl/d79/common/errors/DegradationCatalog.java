package com.zl.d79.common.errors;

import com.zl.d79.common.ResultCode;
import com.zl.d79.common.errors.ApiErrorCatalog;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 上代 降级账（任务书「统一 API 错误契约 + 有限恢复策略」的降级状态机读册）。
 *
 * <p><b>为什么存在</b>：降级机制此前真实存在但散落各域（hybrid→lexical、rerank 回退本地、
 * 模型 RetryTemplate 耗尽、工具超时不重试、同步转人工、审批审计 fail-closed……），
 * 全部只写在各件 javadoc 里，不可枚举、不可对账——「降级了什么、影响是什么、怎么恢复」
 * 无法一页讲清，运行手册只能靠考古。本册把在册降级路径收口为封闭枚举，
 * 每条给出：触发条件 → API 面表现 → 业务影响 → 恢复动作，运行手册草稿直接由本册生成。</p>
 *
 * <p>稳定键两种形制：① reasonCode 家族成员名（可回 {@link ApiErrorCatalog} 解析 API 码）；
 * ② 域专有键（{@code search.vectorArm}/{@code AUDIT_UNAVAILABLE}）——对应触发面在册无
 * reasonCode（hybrid 向量臂 catch-continue 仅 log、审批审计不可用回滚态），本册即其唯一
 * 机读权威；新增专有键必须同判据，禁变相绕过映射核对。</p>
 *
 * <p><b>纪律</b>：新增降级路径必须同步入册（测试守卫核对每条的关联键在
 * {@link ApiErrorCatalog#reasonIndex()} 或既有 ResultCode 中存在）；
 * 「失败不伪装」是全部条目的共同底线——任何降级成功形态都必须留下可机读的原因码，
 * 不允许把降级静默成正常成功。</p>
 */
public enum DegradationCatalog {

    /** 混合检索向量臂不可用 → 词法臂独立返回。 */
    HYBRID_TO_LEXICAL("search.vectorArm",
            "Embedding/向量检索不可用或超时（hybrid 模式）",
            ResultCode.SUCCESS,
            "召回退化为纯词法，语义近似命中缺失；响应仍带原因码可辨",
            "向量臂恢复后自动回到 hybrid，无需变更；持续则查 DEPENDENCY_UNAVAILABLE/AI_UNAVAILABLE 与 embedding 台账",
            "SEARCH"),

    /** 远端重排失败/超时/禁用 → 本地词法重排。 */
    RERANK_FALLBACK_LOCAL("RERANK_FALLBACK_LOCAL",
            "bailian 重排端口失败、超时或 key 缺失（rerank 实验/在线面）",
            ResultCode.SUCCESS,
            "排序质量退化为本地词法分数；stats.provider 与 reasonCode 双账可辨",
            "修复远端配置（AI_CONFIG_ERROR 轴）后按请求粒度自动恢复",
            "SEARCH"),

    /** Embedding 有界重试耗尽 → 失败上抛，不伪装。 */
    EMBEDDING_BOUNDED_RETRY_EXHAUSTED("EMBEDDING_FAILED",
            "Embedding 调用经 RetryTemplate 有界重试（含 5s/30s 连接与请求超时）仍失败",
            ResultCode.AI_UNAVAILABLE,
            "分块向量化停止；不落库伪向量、不记 chunk 明文（在册纪律）",
            "上游恢复后重触发导入/重建任务；totalAttempts 台账给消耗证据",
            "EMBEDDING"),

    /** 模型重试预算耗尽 → AI_UNAVAILABLE。 */
    MODEL_RETRY_EXHAUSTED("MODEL_TIMEOUT",
            "模型调用 connect 5s/response 30s/totalDeadline 90s 与 maxAttempts 全部耗尽",
            ResultCode.AI_UNAVAILABLE,
            "本轮生成失败；SSE 面按已发帧收尾，不重放",
            "按调用粒度恢复；持续故障看 ModelFailure category 与链预算校验是否被配置变更破坏",
            "MODEL"),

    /** 工具超时不重试 + 副作用未知态观测。 */
    TOOL_TIMEOUT_NO_RETRY("TOOL_TIMEOUT",
            "per-tool timeoutMillis（≤10000）耗尽或预算不等式拒绝执行",
            ResultCode.UPSTREAM_TIMEOUT,
            "工具结果按失败收口；late_completion 计数标记副作用未知态（禁自动重发）",
            "只读工具可由调用方显式重试；预算拒（TOOL_TIMEOUT reasonCode＋DENIED 形）须先修配置不等式",
            "TOOL"),

    /** 同步闭环重试耗尽 → 转人工。 */
    SYNC_RETRY_EXHAUSTED_MANUAL("RETRY_EXHAUSTED",
            "删除/清理同步达 maxAttempts 仍失败（PG/MySQL 双端核对不过）",
            ResultCode.DEPENDENCY_UNAVAILABLE,
            "同步行滞留失败态；向量可能短暂残留（转 orphan 管线收敛）",
            "ADMIN retry 重置尝试计数重放；根因看 PG_UNREACHABLE/CONFIRM_MISMATCH 细分",
            "DB"),

    /** 向量索引失败 → 可恢复态留账可重试。 */
    VECTOR_INDEX_FAILED_RETRYABLE("INDEX_FAILED",
            "向量索引写入或数量核对失败（4223 段）",
    ResultCode.VECTOR_INDEX_FAILED,
            "索引任务停在可恢复失败态，已记录进度；检索走旧快照或降级臂",
            "重试索引任务；数量核对不过时先查 count 台账再重放",
            "DB"),

    /** 审批审计不可用 → 整体回滚 fail-closed。 */
    APPROVAL_AUDIT_UNAVAILABLE_ROLLBACK("AUDIT_UNAVAILABLE",
            "审批器缺件或审计台账写入失败（5003）",
            ResultCode.APPROVAL_AUDIT_UNAVAILABLE,
            "本次审批不生效并整体回滚——审计不可信则审批不可信（fail-closed，宁可拒绝不误批）",
            "恢复审计载体后重新裁决；重放天然幂等（同人同键重放不重复生效）",
            "APPROVAL");

    /** 稳定关联键：reasonCode 家族成员名（AUDIT_UNAVAILABLE 为审计面专有键，不对应 reasonCode）。 */
    private final String triggerKey;

    /** 触发条件（人读，运行手册直接引用）。 */
    private final String triggerCondition;

    /** API 面收口码（与 {@link ApiErrorCatalog} 分类账同轴）。 */
    private final ResultCode apiCode;

    /** 业务影响。 */
    private final String impact;

    /** 恢复动作。 */
    private final String recovery;

    /** 故障域轴（排障归属）。 */
    private final String faultAxis;

    DegradationCatalog(String triggerKey, String triggerCondition, ResultCode apiCode,
                       String impact, String recovery, String faultAxis) {
        this.triggerKey = triggerKey;
        this.triggerCondition = triggerCondition;
        this.apiCode = apiCode;
        this.impact = impact;
        this.recovery = recovery;
        this.faultAxis = faultAxis;
    }

    public String triggerKey() {
        return triggerKey;
    }

    public String triggerCondition() {
        return triggerCondition;
    }

    public ResultCode apiCode() {
        return apiCode;
    }

    public String impact() {
        return impact;
    }

    public String recovery() {
        return recovery;
    }

    public String faultAxis() {
        return faultAxis;
    }

    /** 稳定键 → 条目（运行手册/守卫用；未知键返回 null，调用方不得默认归类）。 */
    public static DegradationCatalog find(String triggerKey) {
        Map<String, DegradationCatalog> index = INDEX;
        return index.get(triggerKey);
    }

    private static final Map<String, DegradationCatalog> INDEX = buildIndex();

    private static Map<String, DegradationCatalog> buildIndex() {
        Map<String, DegradationCatalog> index = new LinkedHashMap<>();
        for (DegradationCatalog entry : values()) {
            if (index.put(entry.triggerKey, entry) != null) {
                throw new IllegalStateException("降级账稳定键重复：" + entry.triggerKey);
            }
        }
        return Collections.unmodifiableMap(index);
    }
}
