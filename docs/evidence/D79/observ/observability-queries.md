# D79-R1 观测查询样例（observability-queries）

> 通道：`GET /api/v1/ops/metrics`（只读，身份参数盲区，随容器启动即可用）。
> 本件示例中的**形状**取自 OPS-B 真实链取证（`logs/D79/d79-opsboot-04.log`，
> `D79_BOOT_RUN=true`，4/4 PASS）；具体数值随流量变化，不写死。

## 一、端点契约

```
GET /api/v1/ops/metrics[?prefix=d79.model]
```

- 返回契约＝全仓「HTTP 恒 200 ＋ Result.code」；
- 查询参数出现自报身份键（tenantId/userId/actor/...）→ 拒绝，
  机读码 `OPS_IDENTITY_FORBIDDEN`（OPS-B4 真链断言在案）；
- payload 四段：`requestId`（本次查询自身 trace 锚）/ `channel`（`NOT_INSTALLED`，
  自证非 prometheus 抓取端点）/ `definitions`（指标定义册 15 枚，metrics-catalog 同源）/
  `meters`（当前累计值快照，按名称+tags 机读排序）。

## 二、查询样例

### Q1 全量快照（含定义册）

```powershell
# 真实链取证形制（token 走进程内环境变量注入示例，禁硬编码）
Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/v1/ops/metrics" `
  -Headers @{ Authorization = "Bearer $env:OPS_PROBE_TOKEN" }
```

响应形状（截断示意）：

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "requestId": "f3c2...（TraceIdFilter 生成或复用）",
    "channel": "NOT_INSTALLED",
    "registry": "micrometer-core.SimpleMeterRegistry（树内传递依赖，零新增）",
    "definitions": [ { "name": "d79.api.calls", "kind": "counter",
                       "axes": "controller,outcome", "meaning": "..." }, ...15 枚 ],
    "meters": [
      { "name": "d79.api.calls", "kind": "COUNTER",
        "tags": { "controller": "OpsMetricsController#metrics", "outcome": "ok" },
        "count": 4.0, "max": 1.0, "total": 4.0 },
      { "name": "d79.model.usage.absent", "kind": "COUNTER",
        "tags": { "usageStatus": "NOT_RETURNED" }, "count": 1.0, ... },
      ...
    ]
  }
}
```

### Q2 单环过滤（前缀）

```
GET /api/v1/ops/metrics?prefix=d79.model   → 模型环四指标（calls/duration/tokens/usage.absent）
GET /api/v1/ops/metrics?prefix=d79.api     → API 环（本端点自己的计数也在此，自反可见）
GET /api/v1/ops/metrics?prefix=d79.degradations → 降级臂（arm 细分）
```

### Q3 requestId 贯穿用法（一次排障动线）

1. 入口侧：请求带 `X-Request-Id: <自有ID>`（头名以 `app.access-log.request-id-header`
   配置为准）→ TraceIdFilter **复用**该 ID 并回写响应头（OPS-B2 真链断言：
   入站值＝响应头＝payload.requestId）；
2. 日志侧：`ACCESS_LOG` 的 `CONTROLLER_ACCESS / HTTP_REQUEST / HTTP_RESPONSE` 行与
   `MODEL_CALL` 行同 `traceId` 字段（见 trace-and-redaction-evidence.md 实摘）；
3. 指标侧：快照 `meters` 里按 `tags.controller` 定位该环的 outcome 分布。

### Q4 身份盲区自检（必拒）

```
GET /api/v1/ops/metrics?tenantId=t-victim
→ Result.code=400 段文案，msg 含 "OPS_IDENTITY_FORBIDDEN"（观测面不吃自报身份，OPS-B4）
```

## 三、仪表口径说明（当前可用性）

- **无 actuator/Prometheus/Grafana**：本模块按任务书「按当前指标可用性采集」落地为
  进程内 SimpleMeterRegistry＋快照端点。接入真实 exporter 属新增依赖（POM 变更需授权，
  DA-05/DEC-06 同规），未擅自引入；本册与定义表可直接作为将来 exporter 的映射源。
- 快照值为进程生命周期累计值（重启清零），做速率型观察需两次快照差分。
