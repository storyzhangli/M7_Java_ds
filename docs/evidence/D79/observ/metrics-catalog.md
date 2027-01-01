# D79-R1 指标定义表（metrics-catalog）

> 权威源＝`com.zl.d79.ops.OpsMetrics.METRIC_DEFINITIONS`（代码常量册，OBS2-02 双向对账锁死）；
> 本件为人读投影，枚数与轴以代码为准（当前 15 枚）。
> 采集通道口径：**按当前指标可用性采集**＝树内传递依赖 micrometer-core 1.15.12（留痕
> `docs/temp_docs/D79/dtree-micrometer.txt`）自建 `SimpleMeterRegistry`；
> **未安装 actuator / prometheus exporter**（快照 payload `channel=NOT_INSTALLED` 自证）。

## 一、总表

| # | 指标名 | 类型 | tag 轴 | 挂点（文件→方法） | 语义与纪律 |
|---|--------|------|--------|-------------------|------------|
| 1 | `d79.api.calls` | counter | controller, outcome | `logging/ControllerAccessLogAspect.aroundController` | Controller 方法级请求数；outcome=ok\|error。**异常路径同样计数**（失败必可观测）。计数随访问切面开关（`app.access-log.enabled`，默认开）——关断时 API 环停采，如实申报不打暗桩 |
| 2 | `d79.api.duration` | timer | controller, outcome | 同上 | 方法级耗时（切面计时，隔离视图/序列化开销） |
| 3 | `d79.rag.answers` | counter | status, mocked | `rag/service/RagOrchestrator.answer`（壳形） | RAG 七态终态计数（SUCCESS/RETRIEVAL_FAILED/NO_HIT/CLARIFY_REQUIRED/EVIDENCE_CONFLICT/NO_USABLE_CONTEXT/GENERATION_FAILED）。壳形一处挂点覆盖全部受控出口；参数拒绝类以异常上抛，由 API 环 outcome=error 兜底（RAG 状态轴不掺参数错误） |
| 4 | `d79.rag.duration` | timer | status | 同上 | RAG 端到端耗时（检索+评估+组装+生成+校验全链） |
| 5 | `d79.search.calls` | counter | outcome, reason | `hybrid/HybridSearchService.search`（壳形） | 混合检索调用数；失败细分 reason=异常细分码（机读）。成功 reason=NONE |
| 6 | `d79.search.duration` | timer | outcome | 同上 | 双路+RRF 全程耗时 |
| 7 | `d79.model.calls` | counter | status, mode | `observability/ModelCallRecorder.Call.finish` | 逻辑模型调用计数（SUCCESS/ERROR/CANCELLED × SYNC/STREAM），与 `MODEL_CALL` JSON 日志**同源同终态** |
| 8 | `d79.model.duration` | timer | status | 同上 | start→finish 耗时（含流式全程） |
| 9 | `d79.model.tokens` | counter | type, usageStatus | 同上 | token 累计（type=prompt\|completion\|total）。**仅 Provider 真实返回（AVAILABLE/PARTIAL）才增长；NOT_RETURNED/NOT_SUPPORTED 不产生任何 token 数值**（不伪造纪律，OBS2-04 双臂断言） |
| 10 | `d79.model.usage.absent` | counter | usageStatus | 同上 | usage 缺失声明位（NOT_RETURNED\|NOT_SUPPORTED）——"没有真实 usage"这件事本身可机读 |
| 11 | `d79.tool.calls` | counter | tool, status | `tool/ToolInvokeService`（权威台账同一收口点） | 工具调用计数；status=台账终态（拒绝/超时/失败同样计数） |
| 12 | `d79.tool.duration` | timer | tool, status | 同上 | 工具执行耗时（elapsed 与台账列同口径） |
| 13 | `d79.mcp.calls` | counter | tool, status | `mcp/EquipmentStatusMcpTool.handle` | MCP 入口面计数。**桥接轴如实申报**：MCP transport 线程与 HTTP 请求线程不同树，MDC 无 requestId（台账 traceId 列如实为空=UNTRACKED），经台账 toolName+时间窗关联，不伪造跨进程传递（ObservTraceAxis 同形制） |
| 14 | `d79.degradations` | counter | arm | `hybrid/HybridSearchService.search` 失败臂 | 降级臂计数；arm 只认双路执行失败细分码（VECTOR_INDEX_FAILED/KEYWORD_SEARCH_FAILED），与 DegradationCatalog 词汇对齐；参数拒绝不是降级 |
| 15 | `d79.workflow.runs` | counter | verdict | `workflow/WorkflowEngine.run` 终局 return 前 | 引擎终局 verdict 计数；不变量违例（WF_INVARIANT_*）以异常上抛，由 API 环 outcome=error 兜底可见 |

## 二、轴值域纪律

- tag 值一律机读（枚举名/白名单名）；`OpsMetrics.sanitizeTagValue` 兜底：控制字符剔除、
  64 字符截断、空值→`NONE`；tag 组不成对显式抛错（禁静默丢尾）。
- 指标值只增不伪造：token 无真实 usage 不落 0 值；timer 负值钳 0；counter 负增量静默拒绝。

## 三、TraceId 贯通口径（与指标的关系）

- API/RAG/模型/工具四环的 traceId 与日志 MDC 键 `requestId` 同源
  （`TraceIdFilter` 入口生成/复用＋响应头回写；`ModelCallRecorder.Call` 预捕获跨异步段）。
- 跨线程原语：`RequestTraceContext.capture/runWith/wrap`（虚拟线程/自建执行器恢复 MDC，
  用完还原，OBS2-10 断言）。
- MCP 段为桥接轴（见 #13）；Workflow 引擎为纯函数静态件，其 verdict 计数不依赖线程上下文。

## 四、可用性边界（如实申报）

- 无 actuator/prometheus：查询面＝`GET /api/v1/ops/metrics`（只读快照，含本册定义）。
- API 环计数随访问切面开关停采；其余六环不受该开关影响。
- workflow 环只计"通过全部门禁的真终局"；引擎异常违例走 API 环兜底。
