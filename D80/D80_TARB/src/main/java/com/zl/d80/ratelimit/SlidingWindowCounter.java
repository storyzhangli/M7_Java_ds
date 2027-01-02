package com.zl.d80.ratelimit;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 双槽近似滑动窗口计数器（限流核心算法，进程内）。
 *
 * <p><b>人话版</b>：把时间切成固定宽度的"槽"，只保留当前槽和上一个槽两格计数。
 * 判断"最近 60 秒来了多少请求"时，取上一槽计数 × 剩余重叠比例 + 当前槽计数，
 * 得到对真实滑动窗口的近似值。内存占用恒定（每键两格），不会随请求量无限增长；
 * 代价是窗口宽度必须 ≥2 段近似，边界处存在最多一个槽宽的估算误差——对限流场景
 * 这是工程上标准的取舍（精度换 O(1) 内存与无锁化简单实现）。</p>
 *
 * <p>并发模型：方法级 {@code synchronized}。单键竞争窗口极短（纯计数），
 * 正确性可测（并发精确放行 N 个），不引入 CAS 重试风暴的复杂度。</p>
 */
final class SlidingWindowCounter {

    /** 槽宽（毫秒）。 */
    private final long windowMillis;

    /** 每槽上限（请求数）。 */
    private final int limit;

    /** 槽起点时间（0=从未使用）。 */
    private final AtomicLong slotStart0 = new AtomicLong(0L);
    private final AtomicLong slotStart1 = new AtomicLong(0L);

    /** 槽内计数。 */
    private final AtomicLong slotCount0 = new AtomicLong(0L);
    private final AtomicLong slotCount1 = new AtomicLong(0L);

    /** 最近一次触碰时间（登记表清扫过期键用）。 */
    private final AtomicLong lastTouch = new AtomicLong(0L);

    SlidingWindowCounter(long windowMillis, int limit) {
        if (windowMillis <= 0) {
            throw new IllegalArgumentException("windowMillis 必须为正");
        }
        if (limit <= 0) {
            throw new IllegalArgumentException("limit 必须为正");
        }
        this.windowMillis = windowMillis;
        this.limit = limit;
        this.lastTouch.set(System.currentTimeMillis());
    }

    /**
     * 尝试放行一个请求。
     *
     * @param nowMillis 当前毫秒时间（外部时钟注入，测试可拨表）
     * @return 决策：允许 / 拒绝（含建议 Retry-After 秒数，向上取整）
     */
    synchronized Decision tryAcquire(long nowMillis) {
        long currentStart = (nowMillis / windowMillis) * windowMillis;
        boolean curIsSlot0 = ((currentStart / windowMillis) & 1L) == 0L;

        // 1. 当前槽推进：槽起点落后于本窗口则滚动清零（对手槽保留为上一槽）
        AtomicLong curStart = curIsSlot0 ? slotStart0 : slotStart1;
        AtomicLong curCount = curIsSlot0 ? slotCount0 : slotCount1;
        AtomicLong prevStart = curIsSlot0 ? slotStart1 : slotStart0;
        AtomicLong prevCount = curIsSlot0 ? slotCount1 : slotCount0;
        long curSlotStart = curStart.get();
        if (curSlotStart < currentStart) {
            // 当前槽被滚动为"上一槽"（对侧槽直接淘汰：它对应更早窗口，权重为 0）
            if (prevStart.get() < currentStart - windowMillis) {
                prevStart.set(0L);
                prevCount.set(0L);
            }
            // cur 槽旧值滚动进 prev 槽——仅当旧起点仍是上一窗口才有保留价值
            if (curSlotStart == currentStart - windowMillis) {
                prevStart.set(curSlotStart);
                prevCount.set(curCount.get());
            } else if (curSlotStart > 0L && curSlotStart < currentStart - windowMillis) {
                prevCount.set(0L);
                prevStart.set(0L);
            }
            curStart.set(currentStart);
            curCount.set(0L);
        }

        // 2. 加权估算：上一槽按未重叠比例折算 + 当前槽全计
        long prevWeighted = 0L;
        if (prevStart.get() == currentStart - windowMillis) {
            long elapsed = nowMillis - currentStart;
            // 权重向上取整：限流偏保守（下取整会低估洪峰尾、允许击穿上限）
            long weighted = prevCount.get() * (windowMillis - elapsed);
            prevWeighted = (weighted + windowMillis - 1) / windowMillis;
        }
        long estimated = prevWeighted + curCount.get() + 1L;

        lastTouch.set(nowMillis);
        if (estimated > limit) {
            long retryAfterMs = Math.max(1L, currentStart + windowMillis - nowMillis);
            return new Decision(false,
                    (int) Math.min(Integer.MAX_VALUE, TimeUnit.MILLISECONDS.toSeconds(retryAfterMs) + 1),
                    retryAfterMs);
        }
        curCount.incrementAndGet();
        return new Decision(true, 0, 0);
    }

    /** 当前窗口已计数（观测/断言用）。 */
    synchronized long currentWindowCount(long nowMillis) {
        long currentStart = (nowMillis / windowMillis) * windowMillis;
        boolean curIsSlot0 = ((currentStart / windowMillis) & 1L) == 0L;
        AtomicLong curStart = curIsSlot0 ? slotStart0 : slotStart1;
        AtomicLong curCount = curIsSlot0 ? slotCount0 : slotCount1;
        return curStart.get() == currentStart ? curCount.get() : 0L;
    }

    long lastTouchMillis() {
        return lastTouch.get();
    }

    /** 单键决策结果。 */
    record Decision(boolean allowed, int retryAfterSeconds, long retryAfterMillis) {
    }
}
