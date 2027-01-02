package com.zl.d80.ratelimit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zl.d80.access.AuthContext;
import com.zl.d80.access.AuthContextHolder;
import com.zl.d80.ops.OpsMetrics;
import io.micrometer.core.instrument.Counter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * D80 入站限流过滤器族（RL-F）：拒绝形制、身份轴隔离、响应与日志零泄漏、关断位装配。
 *
 * <p>MockMvc 级（无容器无 DB）——真实 HTTP 形态由 RL-BOOT 族负责，两账分开。</p>
 */
@DisplayName("RL-F｜入站限流过滤器（Mock 请求形制）")
class RateLimitFilterTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    @AfterEach
    void cleanHolder() {
        AuthContextHolder.clear();
    }

    private RateLimitProperties props(int limit, long windowSeconds) {
        RateLimitProperties p = new RateLimitProperties();
        p.setEnabled(true);
        p.setApiLimitPerWindow(limit);
        p.setApiWindowSeconds(windowSeconds);
        return p;
    }

    private RateLimitFilter filter(RateLimitProperties p) {
        return new RateLimitFilter(p,
                new RateLimitRegistry(p.getMaximumKeys(), p.getIdleWindowSweep()), JSON);
    }

    private MockHttpServletRequest post(String uri) {
        MockHttpServletRequest r = new MockHttpServletRequest("POST", uri);
        r.setRemoteAddr("203.0.113.9");
        return r;
    }

    @Test
    @DisplayName("F1 超限拒绝形制：3rd 发 HTTP 200+code=4291+Retry-After，业务链未被调用")
    void rejectionShape() throws Exception {
        RateLimitFilter f = filter(props(2, 60));
        for (int i = 0; i < 2; i++) {
            MockHttpServletResponse resp = new MockHttpServletResponse();
            f.doFilter(post("/api/v1/ai/chat"), resp, new MockFilterChain());
            assertEquals(200, resp.getStatus());
            assertTrue(resp.getContentAsString().isEmpty(), "放行请求不得由 filter 写体");
        }
        MockHttpServletResponse third = new MockHttpServletResponse();
        MockFilterChain chain3 = new MockFilterChain();
        f.doFilter(post("/api/v1/ai/chat"), third, chain3);
        assertEquals(200, third.getStatus(), "统一 HTTP 200 契约（业务码区分）");
        String retryAfter = third.getHeader("Retry-After");
        assertNotNull(retryAfter, "Retry-After 头必须存在");
        int retrySeconds = Integer.parseInt(retryAfter);
        assertTrue(retrySeconds >= 1 && retrySeconds <= 60,
                "Retry-After 必须落在 [1, 窗口宽]，实测=" + retrySeconds);
        JsonNode body = JSON.readTree(third.getContentAsString());
        assertEquals(4291, body.path("code").asInt(), "业务码=RATE_LIMITED");
        assertNotNull(body.path("msg").asText());
        // 零泄漏面：响应体不含键构成/限额数值/身份信息
        String raw = third.getContentAsString();
        assertFalse(raw.contains("203.0.113.9"), "拒绝响应不得回显 IP");
        assertFalse(raw.contains("apiLimit"), "不得回显限额配置字段名");
        assertFalse(raw.toLowerCase().contains("auth"), "不得回显身份面");
        assertNull(chain3.getRequest(), "被拒请求绝不能进入下游链（无限排队/透传反证）");
    }

    @Test
    @DisplayName("F2 可信身份轴隔离：tenantA 与 tenantB 各自独立计数（互不连坐）")
    void identityAxisIsolation() throws Exception {
        RateLimitFilter f = filter(props(2, 60));
        AuthContextHolder.restore(new AuthContext("u-a", "t-A", "d1", Set.of(), "USER"));
        for (int i = 0; i < 2; i++) {
            f.doFilter(post("/api/v1/ai/chat"), new MockHttpServletResponse(), new MockFilterChain());
        }
        MockHttpServletResponse aThird = new MockHttpServletResponse();
        f.doFilter(post("/api/v1/ai/chat"), aThird, new MockFilterChain());
        assertEquals(4291, JSON.readTree(aThird.getContentAsString()).path("code").asInt(),
                "tenantA 第 3 发必拒");
        // 换租户：同 filter 同窗内 B 不受 A 洪峰连坐
        AuthContextHolder.restore(new AuthContext("u-b", "t-B", "d2", Set.of(), "USER"));
        MockHttpServletResponse bFirst = new MockHttpServletResponse();
        MockFilterChain bChain = new MockFilterChain();
        f.doFilter(post("/api/v1/ai/chat"), bFirst, bChain);
        assertNotNull(bChain.getRequest(), "tenantB 首发必须放行（轴隔离）");
    }

    @Test
    @DisplayName("F3 未认证退 IP 轴：XFF 伪造头不得改变限流主体（可伪造输入不当授权轴）")
    void ipAxisIgnoresForwardedHeader() throws Exception {
        RateLimitFilter f = filter(props(2, 60));
        for (int i = 0; i < 2; i++) {
            MockHttpServletRequest r = post("/api/v1/ai/chat");
            r.addHeader("X-Forwarded-For", "198.51.100." + i); // 每发换一个伪造源
            f.doFilter(r, new MockHttpServletResponse(), new MockFilterChain());
        }
        MockHttpServletResponse third = new MockHttpServletResponse();
        MockHttpServletRequest spoof = post("/api/v1/ai/chat");
        spoof.addHeader("X-Forwarded-For", "198.51.100.99");
        f.doFilter(spoof, third, new MockFilterChain());
        assertEquals(4291, JSON.readTree(third.getContentAsString()).path("code").asInt(),
                "XFF 不能换键绕过——同 remoteAddr 归同一主体");
    }

    @Test
    @DisplayName("F4 指标入账：allow 与 reject 计数可对账（拒绝必可观测）")
    void metricsAccounting() throws Exception {
        RateLimitProperties p = props(1, 60);
        RateLimitFilter f = filter(p);
        MockHttpServletRequest r1 = post("/api/v1/ai/chat");
        r1.setRemoteAddr("203.0.113." + System.nanoTime()); // 新键隔离历史
        f.doFilter(r1, new MockHttpServletResponse(), new MockFilterChain());
        MockHttpServletRequest r2 = post("/api/v1/ai/chat");
        r2.setRemoteAddr(r1.getRemoteAddr());
        f.doFilter(r2, new MockHttpServletResponse(), new MockFilterChain());

        Counter allow = OpsMetrics.registry().find(OpsMetrics.M_RATE_DECISIONS)
                .tag("layer", "api").tag("decision", "allow").counter();
        Counter reject = OpsMetrics.registry().find(OpsMetrics.M_RATE_DECISIONS)
                .tag("layer", "api").tag("decision", "reject").counter();
        assertNotNull(allow, "allow 事件必须入账（读侧 find，registry 不 get-or-create 造假基线）");
        assertNotNull(reject, "reject 事件必须入账");
        assertTrue(reject.count() >= 1.0, "本例必产生一次拒绝计数");
    }

    @Test
    @DisplayName("F5 词表治理：layer/decision 封闭枚举生效，越界值归 __other__ 不入基数")
    void vocabularyGovernance() {
        OpsMetrics.registerVocabulary("layer", Set.of("api", "model", "sse"));
        OpsMetrics.registerVocabulary("decision", Set.of("allow", "reject", "overflow"));
        // 越界写点（模拟新层名忘登记的演化形态）
        OpsMetrics.count(OpsMetrics.M_RATE_DECISIONS, "layer", "evil-freetext\nvalue", "decision", "allow");
        Counter bucketed = OpsMetrics.registry().find(OpsMetrics.M_RATE_DECISIONS)
                .tag("layer", OpsMetrics.OTHER_BUCKET).counter();
        assertNotNull(bucketed, "越界层名必须归 __other__ 桶");
        assertNull(OpsMetrics.registry().find(OpsMetrics.M_RATE_DECISIONS)
                .tag("layer", "evil-freetext\nvalue").counter(), "自由文本不得成为标签基数");
    }

    @Test
    @DisplayName("F6 关断位装配：enabled 缺省 false 时 filter/registry/bulkhead 均不装配")
    void disabledAssembly() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of())
                .withUserConfiguration(RateLimitConfiguration.class)
                .run(ctx -> {
                    assertFalse(ctx.containsBean("rateLimitFilterRegistration"),
                            "未开闸不得注册过滤器");
                    assertFalse(ctx.containsBean("bulkheadGuard"), "未开闸不得装配舱壁");
                });
        new ApplicationContextRunner()
                .withBean(ObjectMapper.class)
                .withUserConfiguration(RateLimitConfiguration.class)
                .withPropertyValues("app.rate-limit.enabled=true")
                .run(ctx -> {
                    assertTrue(ctx.containsBean("rateLimitFilterRegistration"));
                    assertTrue(ctx.containsBean("bulkheadGuard"));
                    BulkheadGuard guard = ctx.getBean(BulkheadGuard.class);
                    assertEquals(4, guard.capacity("model"), "装配期按配置注册许可");
                    assertEquals(8, guard.capacity("sse"));
                });
    }
}
