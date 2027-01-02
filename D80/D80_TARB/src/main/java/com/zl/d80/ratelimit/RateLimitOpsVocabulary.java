package com.zl.d80.ratelimit;

import com.zl.d80.ops.OpsMetrics;

import java.util.Set;

/**
 * D80 观测词表登记（低基数治理闸的白名单声明面，ADR-D80-04 配套件）。
 *
 * <p>指标 {@code d80.ratelimit.decisions} 的两轴都是封闭枚举：层名与决策形态
 * （词表按轴登记，轴名 layer/decision 为 D80 新轴，与既有轴零冲突）。
 * 越界值会被治理闸归入 {@code __other__} 并计拒收，而不是把自由文本打进
 * 时间序列基数。</p>
 */
final class RateLimitOpsVocabulary {

    private RateLimitOpsVocabulary() {
    }

    /** 装配期调用一次（幂等：OpsMetrics 词表登记为并集语义）。 */
    static void registerLayerAxes() {
        OpsMetrics.registerVocabulary("layer",
                Set.of(RateLimitFilter.LAYER_API,
                        RateLimitConfiguration.LAYER_MODEL,
                        RateLimitConfiguration.LAYER_SSE));
        OpsMetrics.registerVocabulary("decision",
                Set.of("allow", "reject", "overflow"));
    }
}
