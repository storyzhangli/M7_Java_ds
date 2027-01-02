package com.zl.d80.ratelimit;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 限流与资源边界配置（app.rate-limit 节）。
 *
 * <p><b>部署形态适配（ADR-D80-01 的配置面）</b>：当前为单机单实例部署，全部状态
 * 进程内，无 Redis 依赖；{@code enabled} 默认 false（关断位，现网回归零影响），
 * 演练/启用由显式配置开闸。数值给的是本地学习负载的建议基线，非生产容量结论。</p>
 */
@ConfigurationProperties(prefix = "app.rate-limit")
public class RateLimitProperties {

    /** 总开关。false 时过滤器与舱壁均不装配（关断即回到无闸形制，可回退）。 */
    private boolean enabled = false;

    /** API 滑动窗口宽（秒）。 */
    private long apiWindowSeconds = 60;

    /** 单主体（可信 tenant|user 轴，未认证退 ip 轴）每窗口请求上限。 */
    private int apiLimitPerWindow = 300;

    /** 全层共享的"每层独立窗口键上限"表容量（洪泛自保闸）。 */
    private int maximumKeys = 20000;

    /** 键闲置清扫阈值（窗口数倍）：超过即回收，防键空间膨胀。 */
    private long idleWindowSweep = 4;

    /** 模型并发许可（同一 JVM 同时在途的真实模型调用上限）。 */
    private int modelPermits = 4;

    /** SSE 活动流并发许可（同时挂着的 /chat/stream 长连接上限）。 */
    private int ssePermits = 8;

    /** 舱壁等待预算（毫秒）；0=纯 fail-fast。预算内拿不到即拒绝，绝不无界排队。 */
    private long bulkheadWaitMillis = 0;

    /** 放行是否也计指标（false=只计拒绝；高负载下可关，观测自保）。 */
    private boolean recordAllow = true;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public long getApiWindowSeconds() {
        return apiWindowSeconds;
    }

    public void setApiWindowSeconds(long apiWindowSeconds) {
        this.apiWindowSeconds = apiWindowSeconds;
    }

    public int getApiLimitPerWindow() {
        return apiLimitPerWindow;
    }

    public void setApiLimitPerWindow(int apiLimitPerWindow) {
        this.apiLimitPerWindow = apiLimitPerWindow;
    }

    public int getMaximumKeys() {
        return maximumKeys;
    }

    public void setMaximumKeys(int maximumKeys) {
        this.maximumKeys = maximumKeys;
    }

    public long getIdleWindowSweep() {
        return idleWindowSweep;
    }

    public void setIdleWindowSweep(long idleWindowSweep) {
        this.idleWindowSweep = idleWindowSweep;
    }

    public int getModelPermits() {
        return modelPermits;
    }

    public void setModelPermits(int modelPermits) {
        this.modelPermits = modelPermits;
    }

    public int getSsePermits() {
        return ssePermits;
    }

    public void setSsePermits(int ssePermits) {
        this.ssePermits = ssePermits;
    }

    public long getBulkheadWaitMillis() {
        return bulkheadWaitMillis;
    }

    public void setBulkheadWaitMillis(long bulkheadWaitMillis) {
        this.bulkheadWaitMillis = bulkheadWaitMillis;
    }

    public boolean isRecordAllow() {
        return recordAllow;
    }

    public void setRecordAllow(boolean recordAllow) {
        this.recordAllow = recordAllow;
    }
}
