# 事件／状态轨迹（D76_AW_WSAO 当日交付物②）

- 本代模块：`D76_AW_WSAO`　批次：`D76-R2-full-r2`
- 生成件：`ObservDeliverablesTest#renderTraceFile`（折叠口 `EventStateTrace#fromLedger`）
- 口径：纵向时序（单实例 hop 链）；横向跨轨关联见交付物①，两者判据不重叠
- 事件种类封闭：`STEP_APPEND`（步骤轨只追加）／`STATE_CAS`（状态轨可改写，无步骤轨时的退化形制）

## 一、轨迹汇总

| TraceId | 跳数 | 事件种类 | 耗时合计 | 轨迹末态 | 运行台账终态 | 结构异常 | 可解释形制 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `68ce3e59b18c7f0275649b081a0f912e` | 7 | STEP_APPEND | 496 ms | ANSWERED | ANSWERED | 0 | 0 |
| `ced7589501708a85f80dd41e7c241fae` | 8 | STEP_APPEND | 897 ms | ANSWERED | ANSWERED | 0 | 1 |
| `80ebf18e484388b5f4d0370733a7f8dd` | 3 | STEP_APPEND | 325 ms | ANSWERED | ANSWERED | 0 | 0 |
| `a80f73659090800be1f1e5eb7240902c` | 3 | STEP_APPEND | 256 ms | CLARIFY_REQUIRED | CLARIFY_REQUIRED | 0 | 1 |
| `a77f2dc50aee12664400f419353eb6c4` | 2 | STEP_APPEND | 6 ms | ANSWERED | ANSWERED | 0 | 1 |
| `303239f430c50b666b69ac4ad2e50365` | 3 | STEP_APPEND | 312 ms | GENERATION_FAILED | GENERATION_FAILED | 0 | 0 |
| `8a66cbd4a34720d5dba9186309108e80` | 3 | STEP_APPEND | 275 ms | REJECTED | REJECTED | 0 | 0 |

- 轨迹条数＝TraceId 桶数＝7；异常合计=0；形制合计=3；事件种类集=STEP_APPEND

## 二、逐实例 hop 表

### TraceId `68ce3e59b18c7f0275649b081a0f912e`

| seq | 事件种类 | 步骤名称 | 迁移前态 | 迁移后态 | 耗时 | 结论码 | 失败码 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | STEP_APPEND | AUTHZ/GOVERNANCE | ORIGIN | APPROVED | 5 ms | — | — |
| 2 | STEP_APPEND | CLASSIFY/INTENT_CLASSIFY | APPROVED | ANSWERED | 8 ms | — | — |
| 3 | STEP_APPEND | CONTEXT_LOAD/EVIDENCE_RETRIEVAL | ANSWERED | TOOL_OK | 120 ms | — | — |
| 4 | STEP_APPEND | RETRIEVE/EVIDENCE_RETRIEVAL | TOOL_OK | TOOL_OK | 90 ms | — | — |
| 5 | STEP_APPEND | RISK_GATE/GOVERNANCE | TOOL_OK | APPROVED | 10 ms | — | — |
| 6 | STEP_APPEND | EMIT/ANSWER_GENERATION | APPROVED | ANSWERED | 260 ms | — | — |
| 7 | STEP_APPEND | AUDIT/GOVERNANCE | ANSWERED | ANSWERED | 3 ms | — | — |

- 跳数＝7，耗时合计＝496 ms，轨迹末态＝ANSWERED，RUN 轨终态＝ANSWERED，闭合＝HELD

```mermaid
graph TD
  H1["1 AUTHZ/GOVERNANCE -> APPROVED"]
  H2["2 CLASSIFY/INTENT_CLASSIFY -> ANSWERED"]
  H3["3 CONTEXT_LOAD/EVIDENCE_RETRIEVAL -> TOOL_OK"]
  H4["4 RETRIEVE/EVIDENCE_RETRIEVAL -> TOOL_OK"]
  H5["5 RISK_GATE/GOVERNANCE -> APPROVED"]
  H6["6 EMIT/ANSWER_GENERATION -> ANSWERED"]
  H7["7 AUDIT/GOVERNANCE -> ANSWERED"]
  H1 --> H2
  H2 --> H3
  H3 --> H4
  H4 --> H5
  H5 --> H6
  H6 --> H7
```

### TraceId `ced7589501708a85f80dd41e7c241fae`

| seq | 事件种类 | 步骤名称 | 迁移前态 | 迁移后态 | 耗时 | 结论码 | 失败码 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | STEP_APPEND | AUTHZ/GOVERNANCE | ORIGIN | APPROVED | 6 ms | — | — |
| 2 | STEP_APPEND | CLASSIFY/INTENT_CLASSIFY | APPROVED | ANSWERED | 9 ms | — | — |
| 3 | STEP_APPEND | CONTEXT_LOAD/EVIDENCE_RETRIEVAL | ANSWERED | TOOL_OK | 131 ms | — | — |
| 4 | STEP_APPEND | RETRIEVE/EVIDENCE_RETRIEVAL | TOOL_OK | TOOL_EMPTY | 96 ms | — | `NO_EVIDENCE` |
| 5 | STEP_APPEND | RISK_GATE/GOVERNANCE | TOOL_EMPTY | PENDING_APPROVAL | 11 ms | — | — |
| 6 | STEP_APPEND | APPROVAL/GOVERNANCE | PENDING_APPROVAL | APPROVED | 0 ms | — | — |
| 7 | STEP_APPEND | EMIT/ANSWER_GENERATION | APPROVED | GENERATION_FAILED | 640 ms | — | `TOOL_UPSTREAM_ERROR` |
| 8 | STEP_APPEND | AUDIT/GOVERNANCE | GENERATION_FAILED | ANSWERED | 4 ms | — | — |

- 跳数＝8，耗时合计＝897 ms，轨迹末态＝ANSWERED，RUN 轨终态＝ANSWERED，闭合＝HELD
  - 形制：失败码出现在第 5 跳之前，其后仍有无失败跳（恢复后继续，属在册形制）

```mermaid
graph TD
  H1["1 AUTHZ/GOVERNANCE -> APPROVED"]
  H2["2 CLASSIFY/INTENT_CLASSIFY -> ANSWERED"]
  H3["3 CONTEXT_LOAD/EVIDENCE_RETRIEVAL -> TOOL_OK"]
  H4["4 RETRIEVE/EVIDENCE_RETRIEVAL -> TOOL_EMPTY"]
  H5["5 RISK_GATE/GOVERNANCE -> PENDING_APPROVAL"]
  H6["6 APPROVAL/GOVERNANCE -> APPROVED"]
  H7["7 EMIT/ANSWER_GENERATION -> GENERATION_FAILED"]
  H8["8 AUDIT/GOVERNANCE -> ANSWERED"]
  H1 --> H2
  H2 --> H3
  H3 --> H4
  H4 --> H5
  H5 --> H6
  H6 --> H7
  H7 --> H8
```

### TraceId `80ebf18e484388b5f4d0370733a7f8dd`

| seq | 事件种类 | 步骤名称 | 迁移前态 | 迁移后态 | 耗时 | 结论码 | 失败码 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | STEP_APPEND | AUTHZ/GOVERNANCE | ORIGIN | APPROVED | 5 ms | — | — |
| 2 | STEP_APPEND | RETRIEVE/EVIDENCE_RETRIEVAL | APPROVED | TOOL_OK | 80 ms | — | — |
| 3 | STEP_APPEND | EMIT/ANSWER_GENERATION | TOOL_OK | ANSWERED | 240 ms | — | — |

- 跳数＝3，耗时合计＝325 ms，轨迹末态＝ANSWERED，RUN 轨终态＝ANSWERED，闭合＝HELD

```mermaid
graph TD
  H1["1 AUTHZ/GOVERNANCE -> APPROVED"]
  H2["2 RETRIEVE/EVIDENCE_RETRIEVAL -> TOOL_OK"]
  H3["3 EMIT/ANSWER_GENERATION -> ANSWERED"]
  H1 --> H2
  H2 --> H3
```

### TraceId `a80f73659090800be1f1e5eb7240902c`

| seq | 事件种类 | 步骤名称 | 迁移前态 | 迁移后态 | 耗时 | 结论码 | 失败码 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | STEP_APPEND | AUTHZ/GOVERNANCE | ORIGIN | APPROVED | 6 ms | — | — |
| 2 | STEP_APPEND | RETRIEVE/EVIDENCE_RETRIEVAL | APPROVED | TOOL_EMPTY | 70 ms | — | `NO_EVIDENCE` |
| 3 | STEP_APPEND | EMIT/ANSWER_GENERATION | TOOL_EMPTY | CLARIFY_REQUIRED | 180 ms | — | — |

- 跳数＝3，耗时合计＝256 ms，轨迹末态＝CLARIFY_REQUIRED，RUN 轨终态＝CLARIFY_REQUIRED，闭合＝HELD
  - 形制：失败码出现在第 3 跳之前，其后仍有无失败跳（恢复后继续，属在册形制）

```mermaid
graph TD
  H1["1 AUTHZ/GOVERNANCE -> APPROVED"]
  H2["2 RETRIEVE/EVIDENCE_RETRIEVAL -> TOOL_EMPTY"]
  H3["3 EMIT/ANSWER_GENERATION -> CLARIFY_REQUIRED"]
  H1 --> H2
  H2 --> H3
```

### TraceId `a77f2dc50aee12664400f419353eb6c4`

| seq | 事件种类 | 步骤名称 | 迁移前态 | 迁移后态 | 耗时 | 结论码 | 失败码 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | STEP_APPEND | AUTHZ/GOVERNANCE | ORIGIN | DENIED | 4 ms | — | `TOOL_DENIED_SCOPE` |
| 2 | STEP_APPEND | AUDIT/GOVERNANCE | DENIED | ANSWERED | 2 ms | — | — |

- 跳数＝2，耗时合计＝6 ms，轨迹末态＝ANSWERED，RUN 轨终态＝ANSWERED，闭合＝HELD
  - 形制：失败码出现在第 2 跳之前，其后仍有无失败跳（恢复后继续，属在册形制）

```mermaid
graph TD
  H1["1 AUTHZ/GOVERNANCE -> DENIED"]
  H2["2 AUDIT/GOVERNANCE -> ANSWERED"]
  H1 --> H2
```

### TraceId `303239f430c50b666b69ac4ad2e50365`

| seq | 事件种类 | 步骤名称 | 迁移前态 | 迁移后态 | 耗时 | 结论码 | 失败码 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | STEP_APPEND | AUTHZ/GOVERNANCE | ORIGIN | APPROVED | 7 ms | — | — |
| 2 | STEP_APPEND | RETRIEVE/EVIDENCE_RETRIEVAL | APPROVED | TOOL_EMPTY | 95 ms | — | `TOOL_UPSTREAM_ERROR` |
| 3 | STEP_APPEND | EMIT/ANSWER_GENERATION | TOOL_EMPTY | GENERATION_FAILED | 210 ms | — | `TOOL_UPSTREAM_ERROR` |

- 跳数＝3，耗时合计＝312 ms，轨迹末态＝GENERATION_FAILED，RUN 轨终态＝GENERATION_FAILED，闭合＝HELD

```mermaid
graph TD
  H1["1 AUTHZ/GOVERNANCE -> APPROVED"]
  H2["2 RETRIEVE/EVIDENCE_RETRIEVAL -> TOOL_EMPTY"]
  H3["3 EMIT/ANSWER_GENERATION -> GENERATION_FAILED"]
  H1 --> H2
  H2 --> H3
```

### TraceId `8a66cbd4a34720d5dba9186309108e80`

| seq | 事件种类 | 步骤名称 | 迁移前态 | 迁移后态 | 耗时 | 结论码 | 失败码 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | STEP_APPEND | AUTHZ/GOVERNANCE | ORIGIN | APPROVED | 5 ms | — | — |
| 2 | STEP_APPEND | CONTEXT_LOAD/EVIDENCE_RETRIEVAL | APPROVED | TOOL_OK | 120 ms | — | — |
| 3 | STEP_APPEND | EMIT/ANSWER_GENERATION | TOOL_OK | REJECTED | 150 ms | — | `APPROVAL_TICKET_EXPIRED` |

- 跳数＝3，耗时合计＝275 ms，轨迹末态＝REJECTED，RUN 轨终态＝REJECTED，闭合＝HELD

```mermaid
graph TD
  H1["1 AUTHZ/GOVERNANCE -> APPROVED"]
  H2["2 CONTEXT_LOAD/EVIDENCE_RETRIEVAL -> TOOL_OK"]
  H3["3 EMIT/ANSWER_GENERATION -> REJECTED"]
  H1 --> H2
  H2 --> H3
```

<!-- R1-RUNTIME-BEGIN -->

## 真实执行段（R1·一次真实 HTTP 对话链的完整 TraceId 关联）

- 关联号：`33568dc6eac5674e613221e522dfd1c4`（由入站 `X-Request-Id` 经清洗后建立，非测试自铸）；runId 见下表；链号取本臂 `LoopGuard.newChainId()`。
- 关联范围（统计口径：本臂实采记录数）=9 条；出数轨 STEP、STATE、TOOL、ROUTE、RECOVERY。
- 耗时列口径：STEP 轨取 `finished_at-started_at`，缺任一端落占位 `-1`（与「耗时 0」严格区分）；序号列取库面 `step_seq`。

| 序 | 轨 | 步骤名称 | 状态码 | 失败码 | 耗时(ms) | 关联轴 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | STEP | AUTHZ/INPUT_VALIDATE | ANSWER | 无 | 2 | DIRECT | RUNTIME |
| 2 | STEP | CLASSIFY/INTENT_CLASSIFY | CLARIFY | 无 | 2 | DIRECT | RUNTIME |
| 3 | STEP | CONTEXT_LOAD/EVIDENCE_RETRIEVAL | CLARIFY | 无 | 182 | DIRECT | RUNTIME |
| 4 | STEP | EMIT/ANSWER_GENERATION | CLARIFY | 无 | 0 | DIRECT | RUNTIME |
| 5 | STEP | AUDIT/GOVERNANCE | ANSWER | 无 | 17 | DIRECT | RUNTIME |
| 6 | STATE | AUDIT | SUCCEEDED | 无 | 278 | DIRECT | RUNTIME |
| 7 | ROUTE | KNOWLEDGE_QA／ANSWER | ANSWER | 无 | -1 | DIRECT | RUNTIME |
| 8 | TOOL | search_fault_manual | OK | 无 | 26 | DIRECT | RUNTIME |
| 9 | RECOVERY | EVIDENCE_EMPTY／RETRIEVE | FAILED | NO_EVIDENCE | -1 | BRIDGE | RUNTIME |

- 状态迁移自证：STEP 轨逐行来自 `two_mainline_step`（按 `step_seq` 升序），STATE 轨来自 `two_workflow_state` 的 CAS 版本链；两轨同 traceId 归桶即为「事件轴与状态轴同请求」的关联证据。
- 与本件上文夹具段的区别：上文是构造账的形制演示（来源 `FIXTURE`），本段是真库读出（来源 `RUNTIME`），二者不得合并计数。

<!-- R1-RUNTIME-END -->
