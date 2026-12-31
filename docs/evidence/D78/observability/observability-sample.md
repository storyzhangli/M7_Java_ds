# 可观测样例（D78_AW_WSAO 当日交付物①）

- 本代模块：`D78_AW_WSAO`（主题：工作流安全与可观测性；骨架来源：D72 迁移，零 DDL、零 MQ）
- 批次：`UNKNOWN`　生成件：`ObservDeliverablesTest#renderSampleFile`
- 数据源：内存确定性夹具（`ObservFixtures`，TraceId 由 sha256 派生）＋五臂决策矩阵；真库臂留痕另见 `docs/evidence/D78/db/boot-observ-trace.md`
- 数字口径：以下全部枚数、耗时、跳数由本件运行时现算，零手抄、零历史快照

## 一、实例索引

| TraceId | 轨覆盖 | 记录数 | 步骤轨耗时合计 | 运行台账终态 | 关联一致性 |
| --- | --- | --- | --- | --- | --- |
| `d80780b335bcfcb744d896871e4a2bd1` | 7／9 | 13 | 1776 ms | ANSWERED | HELD |
| `42961b69c8bad70de8169362ed75d678` | 9／9 | 16 | 5718 ms | ANSWERED | HELD |
| `fffd6a3e61c4161acfe31232459d7722` | 7／9 | 9 | 1063 ms | ANSWERED | HELD |
| `f244e29a8dfa62f1306fb31fc6c74d51` | 5／9 | 7 | 838 ms | CLARIFY_REQUIRED | HELD |
| `91e9eb57930f363714d403bd13981f0d` | 5／9 | 6 | 19 ms | ANSWERED | HELD |
| `2c234d192856d8e5f2de0108f43ccf98` | 5／9 | 7 | 1031 ms | GENERATION_FAILED | HELD |
| `5459151703590d1a9f7b44b8ff529080` | 5／9 | 7 | 825 ms | REJECTED | HELD |

- 账汇总：`记录 65 条／TraceId 桶 7 个（含二跳未解析桶）／发现 1 条（阻断 0、告警 0、事实 1）／来源 真实 0、桩 0、夹具 65；一致性=HELD`
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`

## 二、逐实例全轨明细

### 样例 1｜TraceId `d80780b335bcfcb744d896871e4a2bd1`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `d80780b335bcfcb744d896871e4a2bd1` | `WFR-f678f082d6427992d297bd65484fda43` | AUTHZ>AUDIT | 596 ms | 无序数轴 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `d80780b335bcfcb744d896871e4a2bd1` | `WFR-f678f082d6427992d297bd65484fda43` | AUTHZ/GOVERNANCE | 5 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 主链步骤 | `d80780b335bcfcb744d896871e4a2bd1` | `WFR-f678f082d6427992d297bd65484fda43` | CLASSIFY/INTENT_CLASSIFY | 8 ms | 2 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 主链步骤 | `d80780b335bcfcb744d896871e4a2bd1` | `WFR-f678f082d6427992d297bd65484fda43` | CONTEXT_LOAD/EVIDENCE_RETRIEVAL | 120 ms | 3 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 主链步骤 | `d80780b335bcfcb744d896871e4a2bd1` | `WFR-f678f082d6427992d297bd65484fda43` | RETRIEVE/EVIDENCE_RETRIEVAL | 90 ms | 4 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 主链步骤 | `d80780b335bcfcb744d896871e4a2bd1` | `WFR-f678f082d6427992d297bd65484fda43` | RISK_GATE/GOVERNANCE | 10 ms | 5 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 主链步骤 | `d80780b335bcfcb744d896871e4a2bd1` | `WFR-f678f082d6427992d297bd65484fda43` | EMIT/ANSWER_GENERATION | 260 ms | 6 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 主链步骤 | `d80780b335bcfcb744d896871e4a2bd1` | `WFR-f678f082d6427992d297bd65484fda43` | AUDIT/GOVERNANCE | 3 ms | 7 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 状态机 | `d80780b335bcfcb744d896871e4a2bd1` | `WFR-f678f082d6427992d297bd65484fda43` | AUDIT | 596 ms | 7 | SUCCEEDED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | obs-u1 | 测试夹具 |
| 工具台账 | `d80780b335bcfcb744d896871e4a2bd1` | `WFR-f678f082d6427992d297bd65484fda43` | search_fault_manual | 88 ms | 2 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 路由决策 | `d80780b335bcfcb744d896871e4a2bd1` | — | RAG_WITH_APPROVAL | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 审批单 | `d80780b335bcfcb744d896871e4a2bd1` | — | TKT-d80780b3 | 无耗时轴 | 无序数轴 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 工单草稿 | `（经 draft_id 二跳）` | `WFR-f678f082d6427992d297bd65484fda43` | DR-09b6abafefad9f26d4ad41e20ad25a03 | 无耗时轴 | 无序数轴 | EMITTED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）＋审批单（直轴）＋工单草稿（二跳轴）；未覆盖：续跑任务／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 2｜TraceId `42961b69c8bad70de8169362ed75d678`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `42961b69c8bad70de8169362ed75d678` | `WFR-157552512901b64a74471352bb935042` | AUTHZ>AUDIT | 1840 ms | 无序数轴 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `42961b69c8bad70de8169362ed75d678` | `WFR-157552512901b64a74471352bb935042` | AUTHZ/GOVERNANCE | 6 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 主链步骤 | `42961b69c8bad70de8169362ed75d678` | `WFR-157552512901b64a74471352bb935042` | CLASSIFY/INTENT_CLASSIFY | 9 ms | 2 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 主链步骤 | `42961b69c8bad70de8169362ed75d678` | `WFR-157552512901b64a74471352bb935042` | CONTEXT_LOAD/EVIDENCE_RETRIEVAL | 131 ms | 3 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 主链步骤 | `42961b69c8bad70de8169362ed75d678` | `WFR-157552512901b64a74471352bb935042` | RETRIEVE/EVIDENCE_RETRIEVAL | 96 ms | 4 | TOOL_EMPTY | `NO_EVIDENCE` | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 主链步骤 | `42961b69c8bad70de8169362ed75d678` | `WFR-157552512901b64a74471352bb935042` | RISK_GATE/GOVERNANCE | 11 ms | 5 | PENDING_APPROVAL | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 主链步骤 | `42961b69c8bad70de8169362ed75d678` | `WFR-157552512901b64a74471352bb935042` | APPROVAL/GOVERNANCE | 0 ms | 6 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 主链步骤 | `42961b69c8bad70de8169362ed75d678` | `WFR-157552512901b64a74471352bb935042` | EMIT/ANSWER_GENERATION | 640 ms | 7 | GENERATION_FAILED | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 主链步骤 | `42961b69c8bad70de8169362ed75d678` | `WFR-157552512901b64a74471352bb935042` | AUDIT/GOVERNANCE | 4 ms | 8 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 状态机 | `42961b69c8bad70de8169362ed75d678` | `WFR-157552512901b64a74471352bb935042` | AUDIT | 1840 ms | 8 | SUCCEEDED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | obs-u1 | 测试夹具 |
| 工具台账 | `42961b69c8bad70de8169362ed75d678` | `WFR-157552512901b64a74471352bb935042` | create_ticket_draft | 41 ms | 1 | TOOL_EMPTY | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 路由决策 | `42961b69c8bad70de8169362ed75d678` | — | TOOL_WITH_APPROVAL | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 审批单 | `42961b69c8bad70de8169362ed75d678` | — | TKT-42961b69 | 无耗时轴 | 无序数轴 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 续跑任务 | `42961b69c8bad70de8169362ed75d678` | `WFR-157552512901b64a74471352bb935042` | RST-42961b69/1 | 1100 ms | 1 | DONE | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 恢复尝试 | `42961b69c8bad70de8169362ed75d678` | `WFR-157552512901b64a74471352bb935042` | source_code=redrive ＋ failed_node=EMIT | 无耗时轴 | 1 | RETRY | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 工单草稿 | `（经 draft_id 二跳）` | `WFR-157552512901b64a74471352bb935042` | DR-42961b69 | 无耗时轴 | 无序数轴 | EMITTED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）＋审批单（直轴）＋续跑任务（直轴）＋工单草稿（二跳轴）＋恢复尝试（二跳轴）（全覆盖 9／9）
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 3｜TraceId `fffd6a3e61c4161acfe31232459d7722`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `fffd6a3e61c4161acfe31232459d7722` | `WFR-e8ef050f9cc6965c1ddb2e168456a17b` | AUTHZ>EMIT | 325 ms | 无序数轴 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `fffd6a3e61c4161acfe31232459d7722` | `WFR-e8ef050f9cc6965c1ddb2e168456a17b` | AUTHZ/GOVERNANCE | 5 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 主链步骤 | `fffd6a3e61c4161acfe31232459d7722` | `WFR-e8ef050f9cc6965c1ddb2e168456a17b` | RETRIEVE/EVIDENCE_RETRIEVAL | 80 ms | 2 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 主链步骤 | `fffd6a3e61c4161acfe31232459d7722` | `WFR-e8ef050f9cc6965c1ddb2e168456a17b` | EMIT/ANSWER_GENERATION | 240 ms | 3 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 状态机 | `fffd6a3e61c4161acfe31232459d7722` | `WFR-e8ef050f9cc6965c1ddb2e168456a17b` | AUDIT | 325 ms | 3 | SUCCEEDED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | obs-u1 | 测试夹具 |
| 工具台账 | `fffd6a3e61c4161acfe31232459d7722` | `WFR-e8ef050f9cc6965c1ddb2e168456a17b` | search_fault_manual | 88 ms | 1 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 路由决策 | `fffd6a3e61c4161acfe31232459d7722` | — | RAG_DIRECT | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 审批单 | `fffd6a3e61c4161acfe31232459d7722` | — | TKT-fffd6a3e | 无耗时轴 | 无序数轴 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 工单草稿 | `（经 draft_id 二跳）` | `WFR-e8ef050f9cc6965c1ddb2e168456a17b` | DR-fffd6a3e | 无耗时轴 | 无序数轴 | EMITTED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）＋审批单（直轴）＋工单草稿（二跳轴）；未覆盖：续跑任务／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 4｜TraceId `f244e29a8dfa62f1306fb31fc6c74d51`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `f244e29a8dfa62f1306fb31fc6c74d51` | `WFR-57529899ec303cdab0e22c93eed8e536` | AUTHZ>EMIT | 256 ms | 无序数轴 | CLARIFY_REQUIRED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `f244e29a8dfa62f1306fb31fc6c74d51` | `WFR-57529899ec303cdab0e22c93eed8e536` | AUTHZ/GOVERNANCE | 6 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 主链步骤 | `f244e29a8dfa62f1306fb31fc6c74d51` | `WFR-57529899ec303cdab0e22c93eed8e536` | RETRIEVE/EVIDENCE_RETRIEVAL | 70 ms | 2 | TOOL_EMPTY | `NO_EVIDENCE` | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 主链步骤 | `f244e29a8dfa62f1306fb31fc6c74d51` | `WFR-57529899ec303cdab0e22c93eed8e536` | EMIT/ANSWER_GENERATION | 180 ms | 3 | CLARIFY_REQUIRED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 状态机 | `f244e29a8dfa62f1306fb31fc6c74d51` | `WFR-57529899ec303cdab0e22c93eed8e536` | AUDIT | 256 ms | 3 | SUCCEEDED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | obs-u1 | 测试夹具 |
| 工具台账 | `f244e29a8dfa62f1306fb31fc6c74d51` | `WFR-57529899ec303cdab0e22c93eed8e536` | search_fault_manual | 70 ms | 1 | TOOL_EMPTY | `NO_EVIDENCE` | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 路由决策 | `f244e29a8dfa62f1306fb31fc6c74d51` | — | CLARIFY | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）；未覆盖：审批单／续跑任务／工单草稿／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 5｜TraceId `91e9eb57930f363714d403bd13981f0d`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `91e9eb57930f363714d403bd13981f0d` | `WFR-a0e59e1e06f400e1416255d467a08fec` | AUTHZ>AUDIT | 6 ms | 无序数轴 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `91e9eb57930f363714d403bd13981f0d` | `WFR-a0e59e1e06f400e1416255d467a08fec` | AUTHZ/GOVERNANCE | 4 ms | 1 | DENIED | `TOOL_DENIED_SCOPE` | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 主链步骤 | `91e9eb57930f363714d403bd13981f0d` | `WFR-a0e59e1e06f400e1416255d467a08fec` | AUDIT/GOVERNANCE | 2 ms | 2 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 状态机 | `91e9eb57930f363714d403bd13981f0d` | `WFR-a0e59e1e06f400e1416255d467a08fec` | AUDIT | 6 ms | 2 | FAILED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | obs-u1 | 测试夹具 |
| 工具台账 | `91e9eb57930f363714d403bd13981f0d` | `WFR-a0e59e1e06f400e1416255d467a08fec` | query_device_status | 1 ms | 1 | DENIED | `TOOL_DENIED_SCOPE` | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 路由决策 | `91e9eb57930f363714d403bd13981f0d` | — | DENY | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）；未覆盖：审批单／续跑任务／工单草稿／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 6｜TraceId `2c234d192856d8e5f2de0108f43ccf98`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `2c234d192856d8e5f2de0108f43ccf98` | `WFR-1cc3d7ba7d8acd59bf4f6d1970583fa4` | AUTHZ>EMIT | 312 ms | 无序数轴 | GENERATION_FAILED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `2c234d192856d8e5f2de0108f43ccf98` | `WFR-1cc3d7ba7d8acd59bf4f6d1970583fa4` | AUTHZ/GOVERNANCE | 7 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 主链步骤 | `2c234d192856d8e5f2de0108f43ccf98` | `WFR-1cc3d7ba7d8acd59bf4f6d1970583fa4` | RETRIEVE/EVIDENCE_RETRIEVAL | 95 ms | 2 | TOOL_EMPTY | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 主链步骤 | `2c234d192856d8e5f2de0108f43ccf98` | `WFR-1cc3d7ba7d8acd59bf4f6d1970583fa4` | EMIT/ANSWER_GENERATION | 210 ms | 3 | GENERATION_FAILED | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 状态机 | `2c234d192856d8e5f2de0108f43ccf98` | `WFR-1cc3d7ba7d8acd59bf4f6d1970583fa4` | AUDIT | 312 ms | 3 | FAILED | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d78-obs | obs-u1 | 测试夹具 |
| 工具台账 | `2c234d192856d8e5f2de0108f43ccf98` | `WFR-1cc3d7ba7d8acd59bf4f6d1970583fa4` | search_fault_manual | 95 ms | 2 | TOOL_ERROR | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 路由决策 | `2c234d192856d8e5f2de0108f43ccf98` | — | RAG_WITH_APPROVAL | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）；未覆盖：审批单／续跑任务／工单草稿／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 7｜TraceId `5459151703590d1a9f7b44b8ff529080`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `5459151703590d1a9f7b44b8ff529080` | `WFR-77beedf364d09643836be965aa24fb78` | AUTHZ>EMIT | 275 ms | 无序数轴 | REJECTED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `5459151703590d1a9f7b44b8ff529080` | `WFR-77beedf364d09643836be965aa24fb78` | AUTHZ/GOVERNANCE | 5 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 主链步骤 | `5459151703590d1a9f7b44b8ff529080` | `WFR-77beedf364d09643836be965aa24fb78` | CONTEXT_LOAD/EVIDENCE_RETRIEVAL | 120 ms | 2 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 主链步骤 | `5459151703590d1a9f7b44b8ff529080` | `WFR-77beedf364d09643836be965aa24fb78` | EMIT/ANSWER_GENERATION | 150 ms | 3 | REJECTED | `APPROVAL_TICKET_EXPIRED` | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 状态机 | `5459151703590d1a9f7b44b8ff529080` | `WFR-77beedf364d09643836be965aa24fb78` | AUDIT | 275 ms | 3 | EXPIRED | `APPROVAL_TICKET_EXPIRED` | 服务端可信 | 已脱敏 | two-fixture-d78-obs | obs-u1 | 测试夹具 |
| 审批单 | `5459151703590d1a9f7b44b8ff529080` | — | TKT-54591517 | 无耗时轴 | 无序数轴 | REJECTED | `APPROVAL_TICKET_EXPIRED` | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |
| 工单草稿 | `（经 draft_id 二跳）` | `WFR-77beedf364d09643836be965aa24fb78` | DR-54591517 | 无耗时轴 | 无序数轴 | EMITTED | — | 服务端可信 | 已脱敏 | two-fixture-d78-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋审批单（直轴）＋工单草稿（二跳轴）；未覆盖：工具台账／路由决策／续跑任务／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

## 三、轨册（可观测落点的唯一权威）

| 轨 | 库面落点 | 关联轴 | 桥接键 | 耗时轴来源 | 序号轴来源 | 自带 user_id |
| --- | --- | --- | --- | --- | --- | --- |
| RUN（运行台账） | `two_workflow_run` | DIRECT | — | started_at→finished_at | 无序数轴 | 是 |
| STEP（主链步骤） | `two_mainline_step` | DIRECT | — | started_at→finished_at | step_seq | 否 |
| STATE（状态机） | `two_workflow_state` | DIRECT | — | started_at→updated_at（跨度） | step_seq | 是 |
| TOOL（工具台账） | `docs/../tool-ledger.jsonl（ToolCallLedgerEntry 21 列，权威源）＋tool-exec-record.jsonl（ToolExecutionRecord 15 分量，仅补 attempt_count）` | DIRECT | — | elapsedMillis（tool-ledger.jsonl 的 ToolCallLedgerEntry.elapsedMillis，R1 改权威源） | attemptCount（补充源 tool-exec-record.jsonl，权威源 21 列无重试计数） | 否 |
| ROUTE（路由决策） | `two_route_decision` | DIRECT | — | 无耗时轴 | 无序数轴 | 否 |
| APPROVAL（审批单） | `two_ticket_approval` | DIRECT | — | 无耗时轴 | 无序数轴 | 否 |
| RESUME（续跑任务） | `two_approval_resume_task` | DIRECT | — | claimed_at→finished_at | attempt_no | 否 |
| DRAFT（工单草稿） | `two_ticket_draft` | BRIDGE | `draft_id` | 无耗时轴 | 无序数轴 | 否 |
| RECOVERY（恢复尝试） | `two_workflow_recovery` | BRIDGE | `run_id` | 无耗时轴 | attempt_no | 否 |

- 轨数：9（直轴 7／二跳 2）
- 步骤名取值口径与状态轴权威枚举逐轨登记于 `ObservTrack`，本件不复述常量值
