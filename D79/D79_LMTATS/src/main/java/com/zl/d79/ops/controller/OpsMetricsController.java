package com.zl.d79.ops.controller;

import com.zl.d79.common.Result;
import com.zl.d79.common.ResultCode;
import com.zl.d79.ops.OpsMetrics;
import jakarta.servlet.http.HttpServletRequest;
import com.zl.d79.logging.TraceIdFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 观测指标快照 API（D79-R1 新增，<b>只读</b>）。
 *
 * <p><b>形态说明</b>：本模块未引入 actuator/prometheus exporter（任务书口径
 * "按当前指标可用性采集"），故以仓内既有"HTTP 恒 200 + Result.code"契约
 * 暴露 {@code GET /api/v1/ops/metrics}：definition 册（指标定义表权威源）
 * + 当前累计值快照。查询样例见交付物 observability-queries.md。</p>
 *
 * <p><b>只读纪律</b>：与 {@code WorkflowObservationController} 同族——无写侧映射
 * （测试反射断言），观测通道不长出执行入口。</p>
 *
 * <p><b>身份参数拒绝</b>：查询参数携带自报身份键名一律显式拒绝
 * （{@code OPS_IDENTITY_FORBIDDEN}，与 OBS/审批通道同一取向）：忽略会让攻击面
 * 在日志里隐身。</p>
 *
 * <p><b>输出纪律</b>：快照只含指标名/机读 tag/聚合数值——tag 值在
 * {@link OpsMetrics#sanitizeTagValue} 已消毒，本端点不输出任何请求体、SQL、
 * 连接信息、凭据；traceId 仅回显本次查询自身的 requestId（排障锚点）。</p>
 *
 * @author 项目迭代（D79-R1：日志、指标、Trace 与 Token 统计）
 */
@RestController
@RequestMapping("/api/v1/ops")
public class OpsMetricsController {

    private static final Logger LOG = LoggerFactory.getLogger(OpsMetricsController.class);

    /** 身份字段名黑名单（与 workflow 观测通道 SELF_REPORTED_IDENTITY_KEYS 同族同纪律）。 */
    public static final List<String> SELF_REPORTED_IDENTITY_KEYS =
            List.of("tenantId", "tenant", "userId", "actor", "actorUserId", "approverUserId", "role",
                    "owner");

    /** 拒绝态机读码（测试与交付物按此断言，禁改文案匹配）。 */
    public static final String CODE_IDENTITY_FORBIDDEN = "OPS_IDENTITY_FORBIDDEN";

    /**
     * 无 actuator 声明位：快照 payload 自证当前采集通道形态，防止把本端点误读为
     * prometheus 抓取端点。
     */
    public static final String CHANNEL_ACTUATOR = "NOT_INSTALLED";

    /**
     * 指标快照（唯一端点，只读）。
     *
     * @param prefix 指标名前缀过滤（如 d79.model）；缺省全量
     */
    @GetMapping("/metrics")
    public Result<Map<String, Object>> metrics(@RequestParam(required = false) String prefix,
                                               HttpServletRequest request) {
        String forged = firstIdentityKey(request);
        if (forged != null) {
            LOG.warn("指标快照查询携带自报身份参数，拒绝：键名={}（身份只来自服务端凭据）", forged);
            return Result.fail(ResultCode.PARAM_INVALID.getCode(),
                    "指标查询禁止携带身份参数: " + forged + "（" + CODE_IDENTITY_FORBIDDEN + "）");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("requestId", TraceIdFilter.currentTraceId());
        payload.put("channel", CHANNEL_ACTUATOR);
        payload.put("registry", "micrometer-core.SimpleMeterRegistry（树内传递依赖，零新增）");

        List<Map<String, Object>> definitions = new ArrayList<>();
        for (OpsMetrics.MetricDef def : OpsMetrics.METRIC_DEFINITIONS) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("name", def.name());
            row.put("kind", def.kind());
            row.put("axes", def.axes());
            row.put("meaning", def.meaning());
            definitions.add(row);
        }
        payload.put("definitions", definitions);
        payload.put("meters", OpsMetrics.snapshot(prefix));
        return Result.success(payload);
    }

    /** 首个命中的自报身份参数名（大小写不敏感；无则返回 {@code null}）。 */
    private static String firstIdentityKey(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        for (String name : request.getParameterMap().keySet()) {
            for (String forbidden : SELF_REPORTED_IDENTITY_KEYS) {
                if (forbidden.equalsIgnoreCase(name)) {
                    return name;
                }
            }
        }
        return null;
    }
}
