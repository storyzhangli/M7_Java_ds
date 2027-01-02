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

    /**
     * R2-01 修复：键创建与清扫共用的临界区（即本对象监视器）。
     *
     * <p>原形制 {@code size()>=max → computeIfAbsent} 是 check-then-act——海量<em>不同</em>新键
     * 并发到达时，多个线程都能在彼此 put 落地前通过 size 检查，键数可突破 maximumKeys。
     * 现收敛：既有键走无锁 {@code get}（热路径不持锁）；新键的"二次检查→清扫→计数→创建"
     * 在创建块与 {@code sweep} 的同一监视器内原子完成，size 判据与创建同临界区 →
     * 键数硬上界成立。锁内无网络无 IO，仅 CHM 操作，竞争窗口极小。</p>
     */
    private final Object creationLock = new Object();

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
            synchronized (creationLock) {
                counter = counters.get(key);              // 锁内二次检查（同键并发只建一次）
                if (counter == null) {
                    if (counters.size() >= maximumKeys) {
                        sweepLocked(nowMillis, windowMillis); // 清扫入同临界区：判据一致
                    }
                    if (counters.size() >= maximumKeys) {
                        // 洪泛自保：键表满且新键无历史 → 放行并计溢出，不排队不拒绝（拒绝只会放大）。
                        // R2-01：本分支的"满"判定与任何创建互斥，键数不可能越过 maximumKeys。
                        return new Outcome(new SlidingWindowCounter.Decision(true, 0, 0), true);
                    }
                    counter = new SlidingWindowCounter(windowMillis, limit);
                    counters.put(key, counter);
                }
            }
        }
        return new Outcome(counter.tryAcquire(nowMillis), false);
    }

    /**
     * 清扫（外部周期调用入口）：与创建路径同锁，保证 size 判据全局一致（R2-01）。
     */
    void sweep(long nowMillis, long windowMillis) {
        synchronized (creationLock) {
            sweepLocked(nowMillis, windowMillis);
        }
    }

    /** 清扫实作：调用方必须已持有 {@code creationLock}。 */
    private void sweepLocked(long nowMillis, long windowMillis) {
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
