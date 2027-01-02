package com.zl.d80.ratelimit;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * 限流与资源边界装配（关断位：app.rate-limit.enabled 缺省 false，本配置整体不生效，
 * 现网/回归形态与 D79 完全一致——开关即回退）。
 *
 * <p>过滤器顺序 = AuthContextFilter(HIGHEST+100) 之后（HIGHEST+110）：限流轴必须
 * 读得到可信身份；排在 TraceIdFilter 之后：拒绝响应同样带 trace（日志行经 MDC，
 * 可被 D79 观测链还原）。</p>
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "app.rate-limit", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(RateLimitProperties.class)
public class RateLimitConfiguration {

    /** 观测层名：模型并发（D80 封闭枚举 {api,model,sse}，词表在此登记）。 */
    public static final String LAYER_MODEL = "model";

    /** 观测层名：SSE 活动流并发。 */
    public static final String LAYER_SSE = "sse";

    @Bean
    RateLimitRegistry rateLimitRegistry(RateLimitProperties properties) {
        return new RateLimitRegistry(properties.getMaximumKeys(), properties.getIdleWindowSweep());
    }

    /**
     * 舱壁闸：无配置也允许存在（@ConditionalOnMissingBean），但层注册只发生在
     * 本配置生效时——未开闸进程里 {@code BulkheadGuard} 各层未注册 = 全透传。
     */
    @Bean
    @ConditionalOnMissingBean(BulkheadGuard.class)
    BulkheadGuard bulkheadGuard(RateLimitProperties properties) {
        BulkheadGuard guard = new BulkheadGuard(properties.getBulkheadWaitMillis());
        guard.registerLayer(LAYER_MODEL, properties.getModelPermits());
        guard.registerLayer(LAYER_SSE, properties.getSsePermits());
        // api 层的词表登记与指标初始化不在此处做（OpsMetrics 静态装配面），只登记层枚举
        RateLimitOpsVocabulary.registerLayerAxes();
        return guard;
    }

    @Bean
    FilterRegistrationBean<RateLimitFilter> rateLimitFilterRegistration(
            RateLimitProperties properties,
            RateLimitRegistry registry,
            ObjectMapper objectMapper) {
        FilterRegistrationBean<RateLimitFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new RateLimitFilter(properties, registry, objectMapper));
        registration.addUrlPatterns("/api/*");
        registration.setName("d80RateLimitFilter");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 110);
        return registration;
    }
}
