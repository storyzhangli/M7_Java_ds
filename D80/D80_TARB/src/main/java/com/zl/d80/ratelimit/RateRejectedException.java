package com.zl.d80.ratelimit;

/**
 * 资源边界拒绝异常（舱壁层：模型/SSE 并发预算耗尽）。
 *
 * <p>由 {@code GlobalExceptionHandler} 统一映射为业务码 4291
 * （HTTP 200 + code 契约，另附 Retry-After 头），异常消息只含层名与等待预算，
 * <b>绝不携带请求内容、身份、堆栈或下游地址</b>（D77 输出边界沿袭）。</p>
 */
public class RateRejectedException extends RuntimeException {

    private final String layer;
    private final int retryAfterSeconds;

    public RateRejectedException(String layer, int retryAfterSeconds) {
        super("资源边界闸拒绝：layer=" + layer + "，并发许可在等待预算内不可用");
        this.layer = layer;
        this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
    }

    public String layer() {
        return layer;
    }

    public int retryAfterSeconds() {
        return retryAfterSeconds;
    }
}
