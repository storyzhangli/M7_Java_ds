package com.zl.d80.ratelimit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * D80 滑动窗口与登记表单元族（RL-W）：算法正确性与洪泛自保，纯内存无容器。
 *
 * <p>时钟全部由测试注入（拨表形制），窗口滚动可精确验证，不依赖真实时间流逝。</p>
 */
@DisplayName("RL-W｜滑动窗口计数与登记表自保（单元，注入时钟）")
class RateLimitWindowTest {

    private static SlidingWindowCounter newCounter(long windowMillis, int limit) {
        return new SlidingWindowCounter(windowMillis, limit);
    }

    @Test
    @DisplayName("W1 窗内超限拒绝：limit=3 第 4 发拒；Retry-After 为正且不超过窗口残余")
    void withinWindowReject() {
        SlidingWindowCounter c = newCounter(60_000, 3);
        long t0 = 1_000_000L;
        for (int i = 0; i < 3; i++) {
            assertTrue(c.tryAcquire(t0).allowed(), "第 " + (i + 1) + " 发应放行");
        }
        SlidingWindowCounter.Decision d = c.tryAcquire(t0 + 10);
        assertFalse(d.allowed(), "第 4 发应拒绝");
        assertTrue(d.retryAfterSeconds() >= 1 && d.retryAfterMillis() <= 60_000,
                "Retry-After 必须落在 [1s, 窗口宽] 区间，实测=" + d.retryAfterMillis());
    }

    @Test
    @DisplayName("W2 滚动清零：整窗跨过后再进 3 发全放行（前窗无重叠权重）")
    void windowRoll() {
        SlidingWindowCounter c = newCounter(1_000, 3);
        long t0 = 10_000L;
        for (int i = 0; i < 3; i++) {
            assertTrue(c.tryAcquire(t0).allowed());
        }
        assertFalse(c.tryAcquire(t0 + 100).allowed());
        // 拨过一整窗（prev 无重叠权重）：新窗口首发必须放行；
        // （若只拨 10%：上窗 3 发按 ceil 权重≈2.7→3 仍占顶，保守形制属预期）
        assertTrue(c.tryAcquire(t0 + 2_000).allowed(), "整窗滚过后首发放行");
        assertEquals(1L, c.currentWindowCount(t0 + 2_000), "新窗计数从 1 起");
    }

    @Test
    @DisplayName("W3 近似滑动：上一槽请求按未重叠比例计入本槽（非整窗断层）")
    void weightedOverlap() {
        SlidingWindowCounter c = newCounter(1_000, 10);
        long t0 = 20_000L; // t0 落在窗口边界起点
        for (int i = 0; i < 10; i++) {
            assertTrue(c.tryAcquire(t0 + 10).allowed());
        }
        // 进入下一窗口 10% 处：上一槽 10 发按 90% 权重折入=9 → 本槽第 1 发恰好触顶放行、
        // 第 2 发（9+1+1>10）必拒——若按整窗断层算，此处会有 10 空位（=限流失效）
        assertTrue(c.tryAcquire(t0 + 1100).allowed(), "第 10 加权位恰好可容");
        assertFalse(c.tryAcquire(t0 + 1110).allowed(), "上一窗洪峰的重叠权重必须计入（断层绕过=限流失效）");
        // 拨到窗口 50%：权重≈5，剩余空间内恢复放行
        assertTrue(c.tryAcquire(t0 + 1_500).allowed(), "重叠权重随时间衰减");
    }

    @Test
    @DisplayName("W4 并发精确放行：limit=10、50 线程同窗并发 → 恰好 10 放行（无超卖）")
    void concurrentPrecision() throws Exception {
        SlidingWindowCounter c = newCounter(60_000, 10);
        int threads = 50;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        AtomicInteger passed = new AtomicInteger();
        try {
            for (int i = 0; i < threads; i++) {
                pool.submit(() -> {
                    try {
                        start.await();
                        if (c.tryAcquire(System.currentTimeMillis()).allowed()) {
                            passed.incrementAndGet();
                        }
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    } finally {
                        done.countDown();
                    }
                });
            }
            start.countDown();
            assertTrue(done.await(10, TimeUnit.SECONDS), "并发族必须收束");
        } finally {
            pool.shutdownNow();
        }
        assertEquals(10, passed.get(), "放行数必须精确等于上限（超卖或误杀都是缺陷）");
    }

    @Test
    @DisplayName("W5 参数防御：窗口宽/上限非正即拒建")
    void paramDefense() {
        assertThrows(IllegalArgumentException.class, () -> newCounter(0, 5));
        assertThrows(IllegalArgumentException.class, () -> newCounter(1000, 0));
        assertThrows(IllegalArgumentException.class, () -> new RateLimitRegistry(0, 4));
    }

    @Test
    @DisplayName("W6 登记表洪泛自保：键超上限时新键放行并计 overflow；闲置键可清扫回收")
    void registryFloodSelfProtection() {
        RateLimitRegistry reg = new RateLimitRegistry(3, 2);
        long t0 = 100_000L;
        for (int i = 0; i < 3; i++) {
            RateLimitRegistry.Outcome o = reg.acquire("k" + i, 1_000, 5, t0);
            assertFalse(o.registryOverflow(), "未超限不应报溢出");
        }
        // 表满：第 4 个新键 → 自保放行（overflow=true），不得拒绝也不得排队
        RateLimitRegistry.Outcome flood = reg.acquire("k3", 1_000, 5, t0);
        assertTrue(flood.decision().allowed(), "洪泛自保必须放行");
        assertTrue(flood.registryOverflow(), "自保放行必须计入可观测轴");
        // 已存在的键不受溢出影响，正常走窗口语义
        assertFalse(reg.acquire("k0", 1_000, 5, t0).registryOverflow(), "在册键走正常语义");
        // 拨过闲置阈值后清扫：键位释放
        long later = t0 + 10_000L;
        reg.sweep(later, 1_000);
        assertEquals(0, reg.size(), "闲置超过 idleWindows×窗口 的键必须回收");
    }

    @Test
    @DisplayName("W7 在册键窗内仍按限额拒绝（溢出形态不影响正常键语义）")
    void overflowDoesNotBypassExisting() {
        RateLimitRegistry reg = new RateLimitRegistry(2, 8);
        long t0 = 50_000L;
        reg.acquire("a", 1_000, 2, t0);
        reg.acquire("a", 1_000, 2, t0 + 1);
        RateLimitRegistry.Outcome third = reg.acquire("a", 1_000, 2, t0 + 2);
        assertFalse(third.decision().allowed(), "在册键第 3 发必拒（limit=2）");
        assertFalse(third.registryOverflow());
    }

    @Test
    @DisplayName("W8 R2-01 上界锁死：16 线程×100 不同键并发洪峰→键数恰等于上限、超额全 overflow、零丢失")
    void concurrentDistinctKeyFloodRespectsCap() throws Exception {
        // 修复前形制（size 检查与 computeIfAbsent 分离）在本臂必然被击穿：
        // 多线程都在彼此 put 落地前通过 size 检查，size 可越过 maximumKeys。
        final int cap = 50, threads = 16, keysPer = 100;
        RateLimitRegistry reg = new RateLimitRegistry(cap, 4);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger created = new AtomicInteger();
        AtomicInteger overflow = new AtomicInteger();
        AtomicInteger errors = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            for (int t = 0; t < threads; t++) {
                final int tid = t;
                pool.submit(() -> {
                    try {
                        start.await();
                        for (int i = 0; i < keysPer; i++) {
                            RateLimitRegistry.Outcome o =
                                    reg.acquire("u" + tid + "-k" + i, 60_000L, 999, 1_000_000L);
                            if (o.registryOverflow()) {
                                overflow.incrementAndGet();
                            } else {
                                created.incrementAndGet();
                            }
                        }
                    } catch (Exception ex) {
                        errors.incrementAndGet();
                    }
                });
            }
            start.countDown();
            pool.shutdown();
            assertTrue(pool.awaitTermination(30, TimeUnit.SECONDS),
                    "洪峰必须 30s 内结束（registry 不得无限排队/死锁）");
        } finally {
            pool.shutdownNow();
        }
        assertEquals(0, errors.get(), "并发路径不得抛错");
        assertEquals(cap, reg.size(), "R2-01 核心断言：键数严格钉在上限（==，非 <=：表必满）");
        assertEquals(cap, created.get(), "创建键位的决策数=上限（limit=999 窗内必放行）");
        assertEquals(threads * keysPer - cap, overflow.get(), "超额部分全部自保放行并计 overflow");
        assertTrue(reg.acquire("x-unknown", 60_000L, 999, 1_000_000L).decision().allowed(),
                "overflow 决策仍是放行（业务不被限流器自身故障阻断）");
    }

    @Test
    @DisplayName("W9 清扫与创建并发：2 清扫线程+14 新键线程同跑→上界恒成立、无死锁（R2-01 同锁面）")
    void sweepDuringFloodKeepsCap() throws Exception {
        final int cap = 30, workers = 14, keysPer = 120;
        RateLimitRegistry reg = new RateLimitRegistry(cap, 1);
        // worker 时钟固定 2_000_000；清扫用远未来时刻 → 任何在册键都可被清（激进驱逐，最大化竞态）
        final long workNow = 2_000_000L;
        final long sweepNow = 9_000_000L;
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger errors = new AtomicInteger();
        java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean(false);
        ExecutorService pool = Executors.newFixedThreadPool(workers + 2);
        try {
            for (int t = 0; t < workers; t++) {
                final int tid = t;
                pool.submit(() -> {
                    try {
                        start.await();
                        for (int i = 0; i < keysPer; i++) {
                            reg.acquire("w" + tid + "-k" + i, 500L, 999, workNow);
                        }
                    } catch (Exception ex) {
                        errors.incrementAndGet();
                    }
                });
            }
            for (int s = 0; s < 2; s++) {
                pool.submit(() -> {
                    try {
                        start.await();
                        // 自容终止：时间盒 5s（不可依赖 awaitTermination 之后才置位的 done，
                        // 否则 shutdown 等在永动任务上必然超时——R2 首版自坑，修正于此）
                        long sweepDeadline = System.currentTimeMillis() + 5_000L;
                        while (!done.get() && System.currentTimeMillis() < sweepDeadline) {
                            reg.sweep(sweepNow, 500L);
                            Thread.onSpinWait();
                        }
                    } catch (Exception ex) {
                        errors.incrementAndGet();
                    }
                });
            }
            start.countDown();
            pool.shutdown();
            boolean finished = pool.awaitTermination(30, TimeUnit.SECONDS);
            done.set(true);
            assertTrue(finished, "清扫+创建并发必须 30s 内结束（同锁不成环、无死锁）");
        } finally {
            done.set(true);
            pool.shutdownNow();
        }
        assertEquals(0, errors.get(), "并发路径不得抛错");
        assertTrue(reg.size() <= cap, "任意时刻观测到的键数不得越界，实=" + reg.size());
    }
}
