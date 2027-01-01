# D79-R1 Trace 链与日志脱敏证据（trace-and-redaction-evidence）

> 原始日志：`logs/D79/d79-opsboot-04.log`（`D79_BOOT_RUN=true` 真实容器轮，
> OPS-B 4/4 PASS）；行摘录缓存：`docs/temp_docs/D79/trace-lines-raw.txt`（禁删，交用户处置）。

## 一、一个 requestId 的全链贯穿（真实 HTTP 轮实摘）

取证动线：OPS-B2 臂以入站头 `x-request-id: OPS-E2E-TRACE-1` 请求
`GET /api/v1/ops/metrics?prefix=d79.api`。同一 ID 在**三层日志行＋响应头＋payload** 五处命中：

```log
12:33:11.215 INFO [http-nio-auto-1-exec-1] [traceId=OPS-E2E-TRACE-1] ACCESS_LOG -
  {"event":"CONTROLLER_ACCESS","traceId":"OPS-E2E-TRACE-1","requestId":"OPS-E2E-TRACE-1",
   "controllerMethod":"OpsMetricsController#metrics","elapsedMs":5, ...}

12:33:11.745 INFO [http-nio-auto-1-exec-1] [traceId=OPS-E2E-TRACE-1] ACCESS_LOG -
  {"event":"HTTP_REQUEST","traceId":"OPS-E2E-TRACE-1","requestId":"OPS-E2E-TRACE-1",
   "method":"GET","uri":"/api/v1/ops/metrics","query":"prefix=d79.api",
   "clientIp":"127.0.0.1","headers":{"accept-encoding":"gzi...
   "authorization":"*****","x-request-id":"OPS-E2E-TRACE-1", ...}}

12:33:11.749 INFO [http-nio-auto-1-exec-1] [traceId=OPS-E2E-TRACE-1] ACCESS_LOG -
  {"event":"HTTP_RESPONSE","traceId":"OPS-E2E-TRACE-1","requestId":"OPS-E2E-TRACE-1",
   "method":"GET","uri":"/api/v1/ops/metrics","httpStatus":200,"elapsedMs":656, ...}
```

判定链（OPS-B 断言在案）：

| 贯穿点 | 证据 | 结果 |
|--------|------|------|
| MDC 侧（logback pattern `[traceId=...]`） | 三行日志前缀同 ID | PASS |
| JSON 字段侧（traceId＋requestId 双键） | 三行字段同值 | PASS |
| 入站头复用 | `x-request-id` 原值进 header 记录 | PASS |
| 响应头回写 | OPS-B2 `resp.header == probe` 断言 | PASS |
| 快照 payload 自报 | `data.requestId == probe` 断言 | PASS |
| 线程一致性 | 三行同为 exec-1（单请求单线程树） | PASS |

模型环同轴性：`MODEL_CALL` 行 `"traceId":"OBS2-UT"`（OBS2-04 臂显式传入）与
`RequestTraceContext` 跨虚拟线程恢复断言（OBS2-10）共同证明 MDC 键
`requestId` 为唯一 trace 权威，异步段不脱链。

**桥接轴如实申报**：MCP stdio/transport 线程无 HTTP requestId（协议帧不携带），
其段按 `d79.mcp.calls`＋台账 traceId 列（空=UNTRACKED）经 toolName+时间窗关联，
**不伪造"全链同 requestId"**；Workflow 引擎为纯函数件，verdict 计数不依赖线程上下文。

## 二、日志脱敏证据（本增量面，沿 D77 权威面零削弱）

| 判据 | 实测 | 结论 |
|------|------|------|
| `Authorization` 请求头 | 访问日志行落 `authorization":"*****"`（D77 LogMaskingUtils 既有名单） | PASS |
| token 明文（本轮合成 Bearer 32 字节 hex） | `Select-String 'Bearer [0-9a-f]{32}'` 全日志命中 **0** | PASS |
| 带凭据连接串 | `jdbc:mysql://\S+@\S+` 命中 **0** | PASS |
| 快照端点输出 | OPS-B1 断言 body 不含 `jdbc:`/`Bearer` | PASS |
| MODEL_CALL 白名单 | 字段固定集（traceId/callId/provider/model/usage…），零 prompt 正文、零异常 message（仅 errorType 类名） | PASS（Recorder 既有纪律＋本环指标复用同出口） |
| 合成身份清理 | `two_auth_principal` `d79-ops-%` 前缀 AfterEach 删除（OPS-B 全绿后库内无残留可由 SQL 复核） | PASS |

## 三、可复核命令（本机）

```powershell
Select-String -LiteralPath logs\D79\d79-opsboot-04.log -Pattern 'OPS-E2E-TRACE-1'
Select-String -LiteralPath logs\D79\d79-opsboot-04.log -Pattern 'authorization":"' | Select-Object -First 1
Select-String -LiteralPath logs\D79\d79-opsboot-04.log -Pattern 'Bearer [0-9a-f]{32}'   # 应为 0 命中
```
