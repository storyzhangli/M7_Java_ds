# 可观测样例（D80_AW_WSAO 当日交付物①）

- 本代模块：`D80_AW_WSAO`（主题：工作流安全与可观测性；骨架来源：D72 迁移，零 DDL、零 MQ）
- 批次：`UNKNOWN`　生成件：`ObservDeliverablesTest#renderSampleFile`
- 数据源：内存确定性夹具（`ObservFixtures`，TraceId 由 sha256 派生）＋五臂决策矩阵；真库臂留痕另见 `docs/evidence/D80/db/boot-observ-trace.md`
- 数字口径：以下全部枚数、耗时、跳数由本件运行时现算，零手抄、零历史快照

## 一、实例索引

| TraceId | 轨覆盖 | 记录数 | 步骤轨耗时合计 | 运行台账终态 | 关联一致性 |
| --- | --- | --- | --- | --- | --- |
| `1728e72778ae92ddd2d7e42caeb3992e` | 7／9 | 13 | 1776 ms | ANSWERED | HELD |
| `43f692c451d051bea364cab96a2440a1` | 9／9 | 16 | 5718 ms | ANSWERED | HELD |
| `bf2c14c72a1e9f0cbfb14157b05b847f` | 7／9 | 9 | 1063 ms | ANSWERED | HELD |
| `db6b17eea2d390abdf3c4da56a2410d2` | 5／9 | 7 | 838 ms | CLARIFY_REQUIRED | HELD |
| `13b294b1ae195cd8273b616aeaa26754` | 5／9 | 6 | 19 ms | ANSWERED | HELD |
| `e70561a55b59f692b7f07806e16493e0` | 5／9 | 7 | 1031 ms | GENERATION_FAILED | HELD |
| `49d10b1179236bee5a799cc994a17c8c` | 5／9 | 7 | 825 ms | REJECTED | HELD |

- 账汇总：`记录 65 条／TraceId 桶 7 个（含二跳未解析桶）／发现 1 条（阻断 0、告警 0、事实 1）／来源 真实 0、桩 0、夹具 65；一致性=HELD`
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`

## 二、逐实例全轨明细

### 样例 1｜TraceId `1728e72778ae92ddd2d7e42caeb3992e`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `1728e72778ae92ddd2d7e42caeb3992e` | `WFR-d327819cc90e1a8f5b02f29d1e42b88c` | AUTHZ>AUDIT | 596 ms | 无序数轴 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `1728e72778ae92ddd2d7e42caeb3992e` | `WFR-d327819cc90e1a8f5b02f29d1e42b88c` | AUTHZ/GOVERNANCE | 5 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 主链步骤 | `1728e72778ae92ddd2d7e42caeb3992e` | `WFR-d327819cc90e1a8f5b02f29d1e42b88c` | CLASSIFY/INTENT_CLASSIFY | 8 ms | 2 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 主链步骤 | `1728e72778ae92ddd2d7e42caeb3992e` | `WFR-d327819cc90e1a8f5b02f29d1e42b88c` | CONTEXT_LOAD/EVIDENCE_RETRIEVAL | 120 ms | 3 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 主链步骤 | `1728e72778ae92ddd2d7e42caeb3992e` | `WFR-d327819cc90e1a8f5b02f29d1e42b88c` | RETRIEVE/EVIDENCE_RETRIEVAL | 90 ms | 4 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 主链步骤 | `1728e72778ae92ddd2d7e42caeb3992e` | `WFR-d327819cc90e1a8f5b02f29d1e42b88c` | RISK_GATE/GOVERNANCE | 10 ms | 5 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 主链步骤 | `1728e72778ae92ddd2d7e42caeb3992e` | `WFR-d327819cc90e1a8f5b02f29d1e42b88c` | EMIT/ANSWER_GENERATION | 260 ms | 6 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 主链步骤 | `1728e72778ae92ddd2d7e42caeb3992e` | `WFR-d327819cc90e1a8f5b02f29d1e42b88c` | AUDIT/GOVERNANCE | 3 ms | 7 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 状态机 | `1728e72778ae92ddd2d7e42caeb3992e` | `WFR-d327819cc90e1a8f5b02f29d1e42b88c` | AUDIT | 596 ms | 7 | SUCCEEDED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | obs-u1 | 测试夹具 |
| 工具台账 | `1728e72778ae92ddd2d7e42caeb3992e` | `WFR-d327819cc90e1a8f5b02f29d1e42b88c` | search_fault_manual | 88 ms | 2 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 路由决策 | `1728e72778ae92ddd2d7e42caeb3992e` | — | RAG_WITH_APPROVAL | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 审批单 | `1728e72778ae92ddd2d7e42caeb3992e` | — | TKT-1728e727 | 无耗时轴 | 无序数轴 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 工单草稿 | `（经 draft_id 二跳）` | `WFR-d327819cc90e1a8f5b02f29d1e42b88c` | DR-c7a42eb7f908f080f3ea75f0ee59239d | 无耗时轴 | 无序数轴 | EMITTED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）＋审批单（直轴）＋工单草稿（二跳轴）；未覆盖：续跑任务／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 2｜TraceId `43f692c451d051bea364cab96a2440a1`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `43f692c451d051bea364cab96a2440a1` | `WFR-2aa7b9c7f5479ff2a0492b38323cf4cc` | AUTHZ>AUDIT | 1840 ms | 无序数轴 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `43f692c451d051bea364cab96a2440a1` | `WFR-2aa7b9c7f5479ff2a0492b38323cf4cc` | AUTHZ/GOVERNANCE | 6 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 主链步骤 | `43f692c451d051bea364cab96a2440a1` | `WFR-2aa7b9c7f5479ff2a0492b38323cf4cc` | CLASSIFY/INTENT_CLASSIFY | 9 ms | 2 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 主链步骤 | `43f692c451d051bea364cab96a2440a1` | `WFR-2aa7b9c7f5479ff2a0492b38323cf4cc` | CONTEXT_LOAD/EVIDENCE_RETRIEVAL | 131 ms | 3 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 主链步骤 | `43f692c451d051bea364cab96a2440a1` | `WFR-2aa7b9c7f5479ff2a0492b38323cf4cc` | RETRIEVE/EVIDENCE_RETRIEVAL | 96 ms | 4 | TOOL_EMPTY | `NO_EVIDENCE` | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 主链步骤 | `43f692c451d051bea364cab96a2440a1` | `WFR-2aa7b9c7f5479ff2a0492b38323cf4cc` | RISK_GATE/GOVERNANCE | 11 ms | 5 | PENDING_APPROVAL | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 主链步骤 | `43f692c451d051bea364cab96a2440a1` | `WFR-2aa7b9c7f5479ff2a0492b38323cf4cc` | APPROVAL/GOVERNANCE | 0 ms | 6 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 主链步骤 | `43f692c451d051bea364cab96a2440a1` | `WFR-2aa7b9c7f5479ff2a0492b38323cf4cc` | EMIT/ANSWER_GENERATION | 640 ms | 7 | GENERATION_FAILED | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 主链步骤 | `43f692c451d051bea364cab96a2440a1` | `WFR-2aa7b9c7f5479ff2a0492b38323cf4cc` | AUDIT/GOVERNANCE | 4 ms | 8 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 状态机 | `43f692c451d051bea364cab96a2440a1` | `WFR-2aa7b9c7f5479ff2a0492b38323cf4cc` | AUDIT | 1840 ms | 8 | SUCCEEDED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | obs-u1 | 测试夹具 |
| 工具台账 | `43f692c451d051bea364cab96a2440a1` | `WFR-2aa7b9c7f5479ff2a0492b38323cf4cc` | create_ticket_draft | 41 ms | 1 | TOOL_EMPTY | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 路由决策 | `43f692c451d051bea364cab96a2440a1` | — | TOOL_WITH_APPROVAL | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 审批单 | `43f692c451d051bea364cab96a2440a1` | — | TKT-43f692c4 | 无耗时轴 | 无序数轴 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 续跑任务 | `43f692c451d051bea364cab96a2440a1` | `WFR-2aa7b9c7f5479ff2a0492b38323cf4cc` | RST-43f692c4/1 | 1100 ms | 1 | DONE | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 恢复尝试 | `43f692c451d051bea364cab96a2440a1` | `WFR-2aa7b9c7f5479ff2a0492b38323cf4cc` | source_code=redrive ＋ failed_node=EMIT | 无耗时轴 | 1 | RETRY | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 工单草稿 | `（经 draft_id 二跳）` | `WFR-2aa7b9c7f5479ff2a0492b38323cf4cc` | DR-43f692c4 | 无耗时轴 | 无序数轴 | EMITTED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）＋审批单（直轴）＋续跑任务（直轴）＋工单草稿（二跳轴）＋恢复尝试（二跳轴）（全覆盖 9／9）
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 3｜TraceId `bf2c14c72a1e9f0cbfb14157b05b847f`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `bf2c14c72a1e9f0cbfb14157b05b847f` | `WFR-d6050ecefcde3e1175271ee65ea7fbd7` | AUTHZ>EMIT | 325 ms | 无序数轴 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `bf2c14c72a1e9f0cbfb14157b05b847f` | `WFR-d6050ecefcde3e1175271ee65ea7fbd7` | AUTHZ/GOVERNANCE | 5 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 主链步骤 | `bf2c14c72a1e9f0cbfb14157b05b847f` | `WFR-d6050ecefcde3e1175271ee65ea7fbd7` | RETRIEVE/EVIDENCE_RETRIEVAL | 80 ms | 2 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 主链步骤 | `bf2c14c72a1e9f0cbfb14157b05b847f` | `WFR-d6050ecefcde3e1175271ee65ea7fbd7` | EMIT/ANSWER_GENERATION | 240 ms | 3 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 状态机 | `bf2c14c72a1e9f0cbfb14157b05b847f` | `WFR-d6050ecefcde3e1175271ee65ea7fbd7` | AUDIT | 325 ms | 3 | SUCCEEDED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | obs-u1 | 测试夹具 |
| 工具台账 | `bf2c14c72a1e9f0cbfb14157b05b847f` | `WFR-d6050ecefcde3e1175271ee65ea7fbd7` | search_fault_manual | 88 ms | 1 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 路由决策 | `bf2c14c72a1e9f0cbfb14157b05b847f` | — | RAG_DIRECT | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 审批单 | `bf2c14c72a1e9f0cbfb14157b05b847f` | — | TKT-bf2c14c7 | 无耗时轴 | 无序数轴 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 工单草稿 | `（经 draft_id 二跳）` | `WFR-d6050ecefcde3e1175271ee65ea7fbd7` | DR-bf2c14c7 | 无耗时轴 | 无序数轴 | EMITTED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）＋审批单（直轴）＋工单草稿（二跳轴）；未覆盖：续跑任务／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 4｜TraceId `db6b17eea2d390abdf3c4da56a2410d2`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `db6b17eea2d390abdf3c4da56a2410d2` | `WFR-aa8ecf765d44fc098cab965351a5dca9` | AUTHZ>EMIT | 256 ms | 无序数轴 | CLARIFY_REQUIRED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `db6b17eea2d390abdf3c4da56a2410d2` | `WFR-aa8ecf765d44fc098cab965351a5dca9` | AUTHZ/GOVERNANCE | 6 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 主链步骤 | `db6b17eea2d390abdf3c4da56a2410d2` | `WFR-aa8ecf765d44fc098cab965351a5dca9` | RETRIEVE/EVIDENCE_RETRIEVAL | 70 ms | 2 | TOOL_EMPTY | `NO_EVIDENCE` | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 主链步骤 | `db6b17eea2d390abdf3c4da56a2410d2` | `WFR-aa8ecf765d44fc098cab965351a5dca9` | EMIT/ANSWER_GENERATION | 180 ms | 3 | CLARIFY_REQUIRED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 状态机 | `db6b17eea2d390abdf3c4da56a2410d2` | `WFR-aa8ecf765d44fc098cab965351a5dca9` | AUDIT | 256 ms | 3 | SUCCEEDED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | obs-u1 | 测试夹具 |
| 工具台账 | `db6b17eea2d390abdf3c4da56a2410d2` | `WFR-aa8ecf765d44fc098cab965351a5dca9` | search_fault_manual | 70 ms | 1 | TOOL_EMPTY | `NO_EVIDENCE` | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 路由决策 | `db6b17eea2d390abdf3c4da56a2410d2` | — | CLARIFY | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）；未覆盖：审批单／续跑任务／工单草稿／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 5｜TraceId `13b294b1ae195cd8273b616aeaa26754`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `13b294b1ae195cd8273b616aeaa26754` | `WFR-465d6ee305c1c545b3d621e1e974e1d9` | AUTHZ>AUDIT | 6 ms | 无序数轴 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `13b294b1ae195cd8273b616aeaa26754` | `WFR-465d6ee305c1c545b3d621e1e974e1d9` | AUTHZ/GOVERNANCE | 4 ms | 1 | DENIED | `TOOL_DENIED_SCOPE` | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 主链步骤 | `13b294b1ae195cd8273b616aeaa26754` | `WFR-465d6ee305c1c545b3d621e1e974e1d9` | AUDIT/GOVERNANCE | 2 ms | 2 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 状态机 | `13b294b1ae195cd8273b616aeaa26754` | `WFR-465d6ee305c1c545b3d621e1e974e1d9` | AUDIT | 6 ms | 2 | FAILED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | obs-u1 | 测试夹具 |
| 工具台账 | `13b294b1ae195cd8273b616aeaa26754` | `WFR-465d6ee305c1c545b3d621e1e974e1d9` | query_device_status | 1 ms | 1 | DENIED | `TOOL_DENIED_SCOPE` | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 路由决策 | `13b294b1ae195cd8273b616aeaa26754` | — | DENY | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）；未覆盖：审批单／续跑任务／工单草稿／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 6｜TraceId `e70561a55b59f692b7f07806e16493e0`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `e70561a55b59f692b7f07806e16493e0` | `WFR-94f62702e0f5c54b4b38f83485a169f9` | AUTHZ>EMIT | 312 ms | 无序数轴 | GENERATION_FAILED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `e70561a55b59f692b7f07806e16493e0` | `WFR-94f62702e0f5c54b4b38f83485a169f9` | AUTHZ/GOVERNANCE | 7 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 主链步骤 | `e70561a55b59f692b7f07806e16493e0` | `WFR-94f62702e0f5c54b4b38f83485a169f9` | RETRIEVE/EVIDENCE_RETRIEVAL | 95 ms | 2 | TOOL_EMPTY | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 主链步骤 | `e70561a55b59f692b7f07806e16493e0` | `WFR-94f62702e0f5c54b4b38f83485a169f9` | EMIT/ANSWER_GENERATION | 210 ms | 3 | GENERATION_FAILED | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 状态机 | `e70561a55b59f692b7f07806e16493e0` | `WFR-94f62702e0f5c54b4b38f83485a169f9` | AUDIT | 312 ms | 3 | FAILED | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d80-obs | obs-u1 | 测试夹具 |
| 工具台账 | `e70561a55b59f692b7f07806e16493e0` | `WFR-94f62702e0f5c54b4b38f83485a169f9` | search_fault_manual | 95 ms | 2 | TOOL_ERROR | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 路由决策 | `e70561a55b59f692b7f07806e16493e0` | — | RAG_WITH_APPROVAL | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）；未覆盖：审批单／续跑任务／工单草稿／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 7｜TraceId `49d10b1179236bee5a799cc994a17c8c`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `49d10b1179236bee5a799cc994a17c8c` | `WFR-705e1123a55d636ca994ce307df1d224` | AUTHZ>EMIT | 275 ms | 无序数轴 | REJECTED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `49d10b1179236bee5a799cc994a17c8c` | `WFR-705e1123a55d636ca994ce307df1d224` | AUTHZ/GOVERNANCE | 5 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 主链步骤 | `49d10b1179236bee5a799cc994a17c8c` | `WFR-705e1123a55d636ca994ce307df1d224` | CONTEXT_LOAD/EVIDENCE_RETRIEVAL | 120 ms | 2 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 主链步骤 | `49d10b1179236bee5a799cc994a17c8c` | `WFR-705e1123a55d636ca994ce307df1d224` | EMIT/ANSWER_GENERATION | 150 ms | 3 | REJECTED | `APPROVAL_TICKET_EXPIRED` | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 状态机 | `49d10b1179236bee5a799cc994a17c8c` | `WFR-705e1123a55d636ca994ce307df1d224` | AUDIT | 275 ms | 3 | EXPIRED | `APPROVAL_TICKET_EXPIRED` | 服务端可信 | 已脱敏 | two-fixture-d80-obs | obs-u1 | 测试夹具 |
| 审批单 | `49d10b1179236bee5a799cc994a17c8c` | — | TKT-49d10b11 | 无耗时轴 | 无序数轴 | REJECTED | `APPROVAL_TICKET_EXPIRED` | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |
| 工单草稿 | `（经 draft_id 二跳）` | `WFR-705e1123a55d636ca994ce307df1d224` | DR-49d10b11 | 无耗时轴 | 无序数轴 | EMITTED | — | 服务端可信 | 已脱敏 | two-fixture-d80-obs | — | 测试夹具 |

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
