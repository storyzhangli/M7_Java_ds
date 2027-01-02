package com.zl.d80.ratelimit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * D80 舱壁闸单元族（RL-B）：并发上限、无界排队反证、释放语义。
 */
@DisplayName("RL-B｜舱壁并发闸（单元）")
class BulkheadGuardTest {

    @Test
    @DisplayName("B1 未注册层=空租约透传（无闸与闸拒语义分离），close 无副作用")
    void unregisteredLayerPassThrough() {
        BulkheadGuard g = new BulkheadGuard(0);
        BulkheadGuard.Lease lease = g.tryAcquire("nope");
        assertNotNull(lease, "未注册层必须返回空租约而非 null（null=拒绝语义）");
        lease.close();
        lease.close(); // 幂等
        assertEquals(-1, g.available("nope"));
    }

    @Test
    @DisplayName("B2 许可耗尽 fail-fast：wait=0 时拒绝即时返回（<50ms 证据=不排队）")
    void failFastNoQueueing() {
        BulkheadGuard g = new BulkheadGuard(0);
        g.registerLayer("model", 1);
        BulkheadGuard.Lease first = g.tryAcquire("model");
        assertNotNull(first);
        long t0 = System.nanoTime();
        assertNull(g.tryAcquire("model"), "预算耗尽必须拒绝（null 语义）");
        long elapsedMs = (System.nanoTime() - t0) / 1_000_000;
        assertTrue(elapsedMs < 50, "拒绝不得转化为排队，实测=" + elapsedMs + "ms");
        first.close();
        assertNotNull(g.tryAcquire("model"), "释放后必须可复用（异常恢复轴）");
    }

    @Test
    @DisplayName("B3 等待预算形制：wait>0 时至多等预算、到点拒绝（等待有界=无界排队反证）")
    void boundedWait() {
        BulkheadGuard g = new BulkheadGuard(120);
        g.registerLayer("sse", 1);
        BulkheadGuard.Lease held = g.tryAcquire("sse");
        assertNotNull(held);
        long t0 = System.nanoTime();
        assertNull(g.tryAcquire("sse"));
        long elapsedMs = (System.nanoTime() - t0) / 1_000_000;
        assertTrue(elapsedMs >= 100 && elapsedMs < 600,
                "等待必须落在预算附近（实测=" + elapsedMs + "ms，预算=120ms）");
        held.close();
    }

    @Test
    @DisplayName("B4 并发精确占位：permits=3、10 线程抢 → 同时持有峰值≤3 且放行总数=3")
    void concurrentPrecision() throws Exception {
        BulkheadGuard g = new BulkheadGuard(0);
        g.registerLayer("model", 3);
        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch holdGate = new CountDownLatch(3); // 观测峰值：3 持有者全部就位
        CountDownLatch release = new CountDownLatch(1);
        AtomicInteger acquired = new AtomicInteger();
        AtomicInteger peak = new AtomicInteger();
        try {
            for (int i = 0; i < threads; i++) {
                pool.submit(() -> {
                    try {
                        start.await();
                        BulkheadGuard.Lease lease = g.tryAcquire("model");
                        if (lease != null) {
                            int now = acquired.incrementAndGet();
                            peak.accumulateAndGet(now, Math::max);
                            holdGate.countDown();
                            release.await(5, TimeUnit.SECONDS);
                            lease.close();
                        }
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                });
            }
            start.countDown();
            // 给并发风暴完成占位判定
            assertTrue(holdGate.await(5, TimeUnit.SECONDS), "3 个持有者必须就位");
            assertEquals(3, peak.get(), "同时持有峰值必须恰等于许可数（超卖缺陷即红）");
            release.countDown();
            // 等所有线程收束后许可全量归还
            pool.shutdown();
            assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));
            assertEquals(3, g.available("model"), "终态许可必须全量归还（无泄漏）");
        } finally {
            pool.shutdownNow();
            release.countDown();
        }
    }

    @Test
    @DisplayName("B5 双重 close 不凭空加许可（幂等释放防账外增殖）")
    void doubleCloseIdempotent() {
        BulkheadGuard g = new BulkheadGuard(0);
        g.registerLayer("model", 2);
        BulkheadGuard.Lease lease = g.tryAcquire("model");
        assertNotNull(lease);
        assertEquals(1, g.available("model"));
        lease.close();
        lease.close();
        lease.close();
        assertEquals(2, g.available("model"), "double-close 后许可数不得超出配置上限");
    }

    @Test
    @DisplayName("B6 空租约单例语义：noopLease 恒可用且 close 无副作用")
    void noopLeaseSemantics() {
        BulkheadGuard.Lease a = BulkheadGuard.Lease.noopLease();
        a.close();
        a.close();
        assertNotNull(a);
    }

    @Test
    @DisplayName("B7 重复注册幂等：同层二次注册不扩容（配置钉死面的防误改）")
    void reRegisterIdempotent() {
        BulkheadGuard g = new BulkheadGuard(0);
        g.registerLayer("model", 2);
        g.registerLayer("model", 99);
        assertEquals(2, g.capacity("model"), "先到配置为准");
        assertEquals(2, g.available("model"));
        BulkheadGuard.Lease l1 = g.tryAcquire("model");
        BulkheadGuard.Lease l2 = g.tryAcquire("model");
        assertNotNull(l1);
        assertNotNull(l2);
        assertNull(g.tryAcquire("model"), "容量仍为 2（99 不得生效）");
        l1.close();
        l2.close();
        assertSame(l1.getClass(), l2.getClass());
    }
}
