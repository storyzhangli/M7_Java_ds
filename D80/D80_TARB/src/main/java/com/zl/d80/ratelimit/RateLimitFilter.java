package com.zl.d80.ratelimit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zl.d80.access.AuthContext;
import com.zl.d80.access.AuthContextHolder;
import com.zl.d80.common.Result;
import com.zl.d80.common.ResultCode;
import com.zl.d80.ops.OpsMetrics;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * API 入站限流过滤器（资源边界的"频率"轴）。
 *
 * <p><b>键推导纪律（与 D76 可信身份链一致）</b>：优先 {@code AuthContextHolder}
 * 的可信 tenant|user（请求体内任何身份声明不参与——限流轴本身也是权限面，
 * 用可伪造字段等于给攻击者发"换键绕过"的门票）；无认证上下文时退
 * {@code remoteAddr} IP 轴。<b>不采 X-Forwarded-For</b>：本部署无可信反代，
 * XFF 头可伪造，采信等于放开键伪造（ADR-D80-03）。</p>
 *
 * <p><b>拒绝形制（与统一契约一致）</b>：HTTP 200 + {@code code=4291}（全局
 * "HTTP 层统一返回 200" 契约不动），另附标准 {@code Retry-After} 头供网关/客户端
 * 兼容；响应体只有码与固定文案 + retryAfterSeconds，<b>不回显键构成、限额数值、
 * 身份明细</b>（拒绝响应同样是输出面，D77 边界沿袭）。日志行仅层名+IP 轴哈希前缀，
 * 不打印完整身份。</p>
 */
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);

    /** 观测层名（封闭枚举入 tag，走 OpsMetrics 治理闸）。 */
    static final String LAYER_API = "api";

    private final RateLimitProperties properties;
    private final RateLimitRegistry registry;
    private final ObjectMapper objectMapper;

    public RateLimitFilter(RateLimitProperties properties,
                           RateLimitRegistry registry,
                           ObjectMapper objectMapper) {
        this.properties = properties;
        this.registry = registry;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        long now = System.currentTimeMillis();
        String subjectKey = resolveSubjectKey(request);
        RateLimitRegistry.Outcome outcome = registry.acquire(
                LAYER_API + ":win:" + subjectKey,
                properties.getApiWindowSeconds() * 1000L,
                properties.getApiLimitPerWindow(),
                now);

        if (outcome.registryOverflow()) {
            OpsMetrics.count(M_RATE_METRIC, "layer", LAYER_API, "decision", "overflow");
            log.warn("限流登记表溢出，本次对新键放行（自保形制）：uri={}", request.getRequestURI());
        }

        if (outcome.decision().allowed()) {
            if (properties.isRecordAllow()) {
                OpsMetrics.count(M_RATE_METRIC, "layer", LAYER_API, "decision", "allow");
            }
            chain.doFilter(request, response);
            return;
        }

        OpsMetrics.count(M_RATE_METRIC, "layer", LAYER_API, "decision", "reject");
        // 拒绝行可观测但最小暴露：方法+URI+秒级建议，不打键与身份
        log.warn("入站限流拒绝：method={} uri={} retryAfterSeconds={}",
                request.getMethod(), request.getRequestURI(),
                outcome.decision().retryAfterSeconds());
        writeRejection(response, outcome.decision().retryAfterSeconds());
    }

    /** 可信身份优先、IP 兜底的主体键（仅进程内使用，绝不出现在响应/日志）。 */
    private String resolveSubjectKey(HttpServletRequest request) {
        AuthContext auth = AuthContextHolder.get();
        if (auth != null && auth.tenantId() != null && !auth.tenantId().isBlank()) {
            return "id:" + auth.tenantId() + '|'
                    + (auth.userId() == null ? "-" : auth.userId());
        }
        return "ip:" + request.getRemoteAddr();
    }

    /** 指标名本地引用（常量在 OpsMetrics，缩短本类使用行）。 */
    private static final String M_RATE_METRIC = OpsMetrics.M_RATE_DECISIONS;

    private void writeRejection(HttpServletResponse response, int retryAfterSeconds) throws IOException {
        response.setStatus(HttpServletResponse.SC_OK); // 统一 HTTP 200 契约
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Retry-After", String.valueOf(retryAfterSeconds));
        // D80-R2：层级头与 GlobalExceptionHandler 抛点路径对齐——三闸任一层拒绝，
        // 观测面均可仅凭响应头定位层（R1 本层缺头，被 31 号件未录头掩盖）。
        response.setHeader("X-Rate-Layer", LAYER_API);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("retryAfterSeconds", retryAfterSeconds);
        Result<Map<String, Object>> body =
                new Result<>(ResultCode.RATE_LIMITED.getCode(), ResultCode.RATE_LIMITED.getMsg(), data);
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
