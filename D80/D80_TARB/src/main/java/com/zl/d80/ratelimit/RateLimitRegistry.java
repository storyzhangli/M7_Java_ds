package com.zl.d80.ratelimit;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 限流键登记表：每键一个滑动窗口，带键数硬上限与惰性清扫。
 *
 * <p><b>人话版</b>：限流要"记住每个用户/IP 已经打了多少请求"，记的东西存在这张表里。
 * 表本身也是资源——攻击者用海量随机键就能把它撑爆，所以这里给键数设上限，
 * 超限时先清扫"窗口早已过期"的闲置键；清扫后仍超限（说明是活的洪泛键）就
 * 对<em>新键</em>直接放行并计 overflow 事件——<b>限流器自身故障绝不拖垮业务</b>
 * （fail-open 自保），同时把"限流器被打爆"这件事变成可观测信号。</p>
 *
 * <p>窗口宽度与上限按 (layer, policyKey) 组合从配置取；本类只做键生命周期管理。</p>
 */
final class RateLimitRegistry {

    private final ConcurrentHashMap<String, SlidingWindowCounter> counters = new ConcurrentHashMap<>();

    /** 键数硬上限（洪泛自保闸）。 */
    private final int maximumKeys;

    /** 闲置清扫阈值：lastTouch 落后超过 idleWindows × 窗口宽即视为可清。 */
    private final long idleWindows;

    RateLimitRegistry(int maximumKeys, long idleWindows) {
        if (maximumKeys <= 0) {
            throw new IllegalArgumentException("maximumKeys 必须为正");
        }
        this.maximumKeys = maximumKeys;
        this.idleWindows = Math.max(1L, idleWindows);
    }

    /**
     * 对键尝试放行。
     *
     * @param key          完整键（layer:policy:subject）
     * @param windowMillis 窗口宽
     * @param limit        窗口内上限
     * @param nowMillis    当前毫秒
     * @return 决策；表溢出且键不存在时返回 {@link OverflowDecision#ALLOWED_OVERFLOW} 语义
     *         （allowed=true 且 registryOverflow=true，调用侧计指标）
     */
    Outcome acquire(String key, long windowMillis, int limit, long nowMillis) {
        SlidingWindowCounter counter = counters.get(key);
        if (counter == null) {
            if (counters.size() >= maximumKeys) {
                sweep(nowMillis, windowMillis);
            }
            if (counters.size() >= maximumKeys && !counters.containsKey(key)) {
                // 洪泛自保：键表满且新键无历史 → 放行并计溢出，不排队不拒绝（拒绝只会放大）
                return new Outcome(new SlidingWindowCounter.Decision(true, 0, 0), true);
            }
            counter = counters.computeIfAbsent(key, k -> new SlidingWindowCounter(windowMillis, limit));
        }
        return new Outcome(counter.tryAcquire(nowMillis), false);
    }

    /** 清扫：窗口闲置超 idleWindows 个窗口的键直接移除。 */
    void sweep(long nowMillis, long windowMillis) {
        long idleMillis = windowMillis * idleWindows;
        Iterator<Map.Entry<String, SlidingWindowCounter>> it = counters.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, SlidingWindowCounter> e = it.next();
            if (nowMillis - e.getValue().lastTouchMillis() > idleMillis) {
                it.remove();
            }
        }
    }

    /** 当前键数（观测与测试断言用）。 */
    int size() {
        return counters.size();
    }

    /** 放行/拒绝 + 是否发生过登记表溢出。 */
    record Outcome(SlidingWindowCounter.Decision decision, boolean registryOverflow) {
    }
}
