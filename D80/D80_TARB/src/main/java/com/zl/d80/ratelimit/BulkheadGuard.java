package com.zl.d80.ratelimit;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 舱壁并发闸（bulkhead，资源边界的"并发"轴）。
 *
 * <p><b>人话版</b>：滑动窗口管"每分钟能来多少请求"，舱壁管"同一时刻最多有几个在干活"。
 * 每层一个固定许可数的信号量：拿到许可才执行，拿不到时<b>最多只等配置的等待预算
 * （tryAcquire 带超时），到点直接拒绝——绝不无界排队</b>。排队无界等于把 429 换成
 * 内存堆积 + 响应雪崩，那是更严重的资源越界。</p>
 *
 * <p>释放路径纪律：调用侧一律用 try-with-resources（{@link Lease}），
 * 幂等释放防双还；层未注册返回空租约（"无闸透传"与"闸拒"语义严格分离）。</p>
 */
public final class BulkheadGuard {

    /** 层名 → 许可池。层名封闭枚举：见 {@link RateLimitProperties} 各层 permits。 */
    private final ConcurrentHashMap<String, Semaphore> pools = new ConcurrentHashMap<>();

    private final ConcurrentHashMap<String, Integer> permitsByLayer = new ConcurrentHashMap<>();

    /** 拿不到许可时的等待预算（毫秒）；0=纯 fail-fast。 */
    private final long waitMillis;

    public BulkheadGuard(long waitMillis) {
        this.waitMillis = Math.max(0L, waitMillis);
    }

    /** 注册层的许可数（容器装配期调用；重复注册以先到为准，幂等）。 */
    public void registerLayer(String layer, int permits) {
        permitsByLayer.putIfAbsent(layer, Math.max(1, permits));
        pools.putIfAbsent(layer, new Semaphore(Math.max(1, permits), true));
    }

    /**
     * 尝试占用一个许可。
     *
     * @return 租约；null 表示预算内拿不到（调用侧按拒绝处理，<b>不存在排队占坑</b>）。
     *         层未注册时返回空租约（放行不拦截）——"无闸"与"闸拒"语义必须分离。
     */
    public Lease tryAcquire(String layer) {
        Semaphore pool = pools.get(layer);
        if (pool == null) {
            // 层未注册（配置未开/新层漏注册）：空租约放行——资源闸缺失时宁可无闸不可误杀
            return Lease.noopLease();
        }
        try {
            if (!pool.tryAcquire(waitMillis, TimeUnit.MILLISECONDS)) {
                return null;
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return null;
        }
        return new Lease(pool);
    }

    /** 当前空闲许可数（观测/测试断言用；未注册层返回 -1）。 */
    public int available(String layer) {
        Semaphore pool = pools.get(layer);
        return pool == null ? -1 : pool.availablePermits();
    }

    /** 配置的许可上限（未注册层返回 -1）。 */
    public int capacity(String layer) {
        return permitsByLayer.getOrDefault(layer, -1);
    }

    /**
     * 许可租约：AutoCloseable + 幂等释放（double-close 安全，
     * 防止业务 finally 与框架回调各还一次造成许可凭空变多）。pool=null 为空租约。
     */
    public static final class Lease implements AutoCloseable {

        private final Semaphore pool;
        private final AtomicBoolean released = new AtomicBoolean(false);

        Lease(Semaphore pool) {
            this.pool = pool;
        }

        /** 空租约：close 不做任何释放（无闸层透传形态）。 */
        public static Lease noopLease() {
            return new Lease(null);
        }

        @Override
        public void close() {
            if (pool != null && released.compareAndSet(false, true)) {
                pool.release();
            }
        }
    }
}
