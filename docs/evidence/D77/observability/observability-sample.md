# 可观测样例（D77_AW_WSAO 当日交付物①）

- 本代模块：`D77_AW_WSAO`（主题：工作流安全与可观测性；骨架来源：D72 迁移，零 DDL、零 MQ）
- 批次：`UNKNOWN`　生成件：`ObservDeliverablesTest#renderSampleFile`
- 数据源：内存确定性夹具（`ObservFixtures`，TraceId 由 sha256 派生）＋五臂决策矩阵；真库臂留痕另见 `docs/evidence/D77/db/boot-observ-trace.md`
- 数字口径：以下全部枚数、耗时、跳数由本件运行时现算，零手抄、零历史快照

## 一、实例索引

| TraceId | 轨覆盖 | 记录数 | 步骤轨耗时合计 | 运行台账终态 | 关联一致性 |
| --- | --- | --- | --- | --- | --- |
| `209b2f8a3cd120123c4e21c2e0ebc34f` | 7／9 | 13 | 1776 ms | ANSWERED | HELD |
| `b7fcd9ae2355505435a58e9e35a0bec1` | 9／9 | 16 | 5718 ms | ANSWERED | HELD |
| `7eec146ce03b012a0ee63405e76f6c26` | 7／9 | 9 | 1063 ms | ANSWERED | HELD |
| `47f2a810e80d48f09d78fe09d215a851` | 5／9 | 7 | 838 ms | CLARIFY_REQUIRED | HELD |
| `5826bfc6fa0d0c72722811aac2b5e85b` | 5／9 | 6 | 19 ms | ANSWERED | HELD |
| `aedd428ab6762112cb00c797eb5aab8c` | 5／9 | 7 | 1031 ms | GENERATION_FAILED | HELD |
| `d31be777fcd7cfcb3a1838d336e4e038` | 5／9 | 7 | 825 ms | REJECTED | HELD |

- 账汇总：`记录 65 条／TraceId 桶 7 个（含二跳未解析桶）／发现 1 条（阻断 0、告警 0、事实 1）／来源 真实 0、桩 0、夹具 65；一致性=HELD`
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`

## 二、逐实例全轨明细

### 样例 1｜TraceId `209b2f8a3cd120123c4e21c2e0ebc34f`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `209b2f8a3cd120123c4e21c2e0ebc34f` | `WFR-9850f4ff6d80263365e9674815fb9b1c` | AUTHZ>AUDIT | 596 ms | 无序数轴 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `209b2f8a3cd120123c4e21c2e0ebc34f` | `WFR-9850f4ff6d80263365e9674815fb9b1c` | AUTHZ/GOVERNANCE | 5 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 主链步骤 | `209b2f8a3cd120123c4e21c2e0ebc34f` | `WFR-9850f4ff6d80263365e9674815fb9b1c` | CLASSIFY/INTENT_CLASSIFY | 8 ms | 2 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 主链步骤 | `209b2f8a3cd120123c4e21c2e0ebc34f` | `WFR-9850f4ff6d80263365e9674815fb9b1c` | CONTEXT_LOAD/EVIDENCE_RETRIEVAL | 120 ms | 3 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 主链步骤 | `209b2f8a3cd120123c4e21c2e0ebc34f` | `WFR-9850f4ff6d80263365e9674815fb9b1c` | RETRIEVE/EVIDENCE_RETRIEVAL | 90 ms | 4 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 主链步骤 | `209b2f8a3cd120123c4e21c2e0ebc34f` | `WFR-9850f4ff6d80263365e9674815fb9b1c` | RISK_GATE/GOVERNANCE | 10 ms | 5 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 主链步骤 | `209b2f8a3cd120123c4e21c2e0ebc34f` | `WFR-9850f4ff6d80263365e9674815fb9b1c` | EMIT/ANSWER_GENERATION | 260 ms | 6 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 主链步骤 | `209b2f8a3cd120123c4e21c2e0ebc34f` | `WFR-9850f4ff6d80263365e9674815fb9b1c` | AUDIT/GOVERNANCE | 3 ms | 7 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 状态机 | `209b2f8a3cd120123c4e21c2e0ebc34f` | `WFR-9850f4ff6d80263365e9674815fb9b1c` | AUDIT | 596 ms | 7 | SUCCEEDED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | obs-u1 | 测试夹具 |
| 工具台账 | `209b2f8a3cd120123c4e21c2e0ebc34f` | `WFR-9850f4ff6d80263365e9674815fb9b1c` | search_fault_manual | 88 ms | 2 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 路由决策 | `209b2f8a3cd120123c4e21c2e0ebc34f` | — | RAG_WITH_APPROVAL | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 审批单 | `209b2f8a3cd120123c4e21c2e0ebc34f` | — | TKT-209b2f8a | 无耗时轴 | 无序数轴 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 工单草稿 | `（经 draft_id 二跳）` | `WFR-9850f4ff6d80263365e9674815fb9b1c` | DR-8aeaa2417673a0de42e43c3ba7749bd9 | 无耗时轴 | 无序数轴 | EMITTED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）＋审批单（直轴）＋工单草稿（二跳轴）；未覆盖：续跑任务／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 2｜TraceId `b7fcd9ae2355505435a58e9e35a0bec1`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `b7fcd9ae2355505435a58e9e35a0bec1` | `WFR-87184e46b54f4d560a1d07dab7005dd1` | AUTHZ>AUDIT | 1840 ms | 无序数轴 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `b7fcd9ae2355505435a58e9e35a0bec1` | `WFR-87184e46b54f4d560a1d07dab7005dd1` | AUTHZ/GOVERNANCE | 6 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 主链步骤 | `b7fcd9ae2355505435a58e9e35a0bec1` | `WFR-87184e46b54f4d560a1d07dab7005dd1` | CLASSIFY/INTENT_CLASSIFY | 9 ms | 2 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 主链步骤 | `b7fcd9ae2355505435a58e9e35a0bec1` | `WFR-87184e46b54f4d560a1d07dab7005dd1` | CONTEXT_LOAD/EVIDENCE_RETRIEVAL | 131 ms | 3 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 主链步骤 | `b7fcd9ae2355505435a58e9e35a0bec1` | `WFR-87184e46b54f4d560a1d07dab7005dd1` | RETRIEVE/EVIDENCE_RETRIEVAL | 96 ms | 4 | TOOL_EMPTY | `NO_EVIDENCE` | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 主链步骤 | `b7fcd9ae2355505435a58e9e35a0bec1` | `WFR-87184e46b54f4d560a1d07dab7005dd1` | RISK_GATE/GOVERNANCE | 11 ms | 5 | PENDING_APPROVAL | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 主链步骤 | `b7fcd9ae2355505435a58e9e35a0bec1` | `WFR-87184e46b54f4d560a1d07dab7005dd1` | APPROVAL/GOVERNANCE | 0 ms | 6 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 主链步骤 | `b7fcd9ae2355505435a58e9e35a0bec1` | `WFR-87184e46b54f4d560a1d07dab7005dd1` | EMIT/ANSWER_GENERATION | 640 ms | 7 | GENERATION_FAILED | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 主链步骤 | `b7fcd9ae2355505435a58e9e35a0bec1` | `WFR-87184e46b54f4d560a1d07dab7005dd1` | AUDIT/GOVERNANCE | 4 ms | 8 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 状态机 | `b7fcd9ae2355505435a58e9e35a0bec1` | `WFR-87184e46b54f4d560a1d07dab7005dd1` | AUDIT | 1840 ms | 8 | SUCCEEDED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | obs-u1 | 测试夹具 |
| 工具台账 | `b7fcd9ae2355505435a58e9e35a0bec1` | `WFR-87184e46b54f4d560a1d07dab7005dd1` | create_ticket_draft | 41 ms | 1 | TOOL_EMPTY | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 路由决策 | `b7fcd9ae2355505435a58e9e35a0bec1` | — | TOOL_WITH_APPROVAL | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 审批单 | `b7fcd9ae2355505435a58e9e35a0bec1` | — | TKT-b7fcd9ae | 无耗时轴 | 无序数轴 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 续跑任务 | `b7fcd9ae2355505435a58e9e35a0bec1` | `WFR-87184e46b54f4d560a1d07dab7005dd1` | RST-b7fcd9ae/1 | 1100 ms | 1 | DONE | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 恢复尝试 | `b7fcd9ae2355505435a58e9e35a0bec1` | `WFR-87184e46b54f4d560a1d07dab7005dd1` | source_code=redrive ＋ failed_node=EMIT | 无耗时轴 | 1 | RETRY | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 工单草稿 | `（经 draft_id 二跳）` | `WFR-87184e46b54f4d560a1d07dab7005dd1` | DR-b7fcd9ae | 无耗时轴 | 无序数轴 | EMITTED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）＋审批单（直轴）＋续跑任务（直轴）＋工单草稿（二跳轴）＋恢复尝试（二跳轴）（全覆盖 9／9）
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 3｜TraceId `7eec146ce03b012a0ee63405e76f6c26`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `7eec146ce03b012a0ee63405e76f6c26` | `WFR-21c7c209e56e54152b0abe2f726eb91f` | AUTHZ>EMIT | 325 ms | 无序数轴 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `7eec146ce03b012a0ee63405e76f6c26` | `WFR-21c7c209e56e54152b0abe2f726eb91f` | AUTHZ/GOVERNANCE | 5 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 主链步骤 | `7eec146ce03b012a0ee63405e76f6c26` | `WFR-21c7c209e56e54152b0abe2f726eb91f` | RETRIEVE/EVIDENCE_RETRIEVAL | 80 ms | 2 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 主链步骤 | `7eec146ce03b012a0ee63405e76f6c26` | `WFR-21c7c209e56e54152b0abe2f726eb91f` | EMIT/ANSWER_GENERATION | 240 ms | 3 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 状态机 | `7eec146ce03b012a0ee63405e76f6c26` | `WFR-21c7c209e56e54152b0abe2f726eb91f` | AUDIT | 325 ms | 3 | SUCCEEDED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | obs-u1 | 测试夹具 |
| 工具台账 | `7eec146ce03b012a0ee63405e76f6c26` | `WFR-21c7c209e56e54152b0abe2f726eb91f` | search_fault_manual | 88 ms | 1 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 路由决策 | `7eec146ce03b012a0ee63405e76f6c26` | — | RAG_DIRECT | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 审批单 | `7eec146ce03b012a0ee63405e76f6c26` | — | TKT-7eec146c | 无耗时轴 | 无序数轴 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 工单草稿 | `（经 draft_id 二跳）` | `WFR-21c7c209e56e54152b0abe2f726eb91f` | DR-7eec146c | 无耗时轴 | 无序数轴 | EMITTED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）＋审批单（直轴）＋工单草稿（二跳轴）；未覆盖：续跑任务／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 4｜TraceId `47f2a810e80d48f09d78fe09d215a851`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `47f2a810e80d48f09d78fe09d215a851` | `WFR-22ce700000f6c314a39d001cbca65d30` | AUTHZ>EMIT | 256 ms | 无序数轴 | CLARIFY_REQUIRED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `47f2a810e80d48f09d78fe09d215a851` | `WFR-22ce700000f6c314a39d001cbca65d30` | AUTHZ/GOVERNANCE | 6 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 主链步骤 | `47f2a810e80d48f09d78fe09d215a851` | `WFR-22ce700000f6c314a39d001cbca65d30` | RETRIEVE/EVIDENCE_RETRIEVAL | 70 ms | 2 | TOOL_EMPTY | `NO_EVIDENCE` | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 主链步骤 | `47f2a810e80d48f09d78fe09d215a851` | `WFR-22ce700000f6c314a39d001cbca65d30` | EMIT/ANSWER_GENERATION | 180 ms | 3 | CLARIFY_REQUIRED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 状态机 | `47f2a810e80d48f09d78fe09d215a851` | `WFR-22ce700000f6c314a39d001cbca65d30` | AUDIT | 256 ms | 3 | SUCCEEDED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | obs-u1 | 测试夹具 |
| 工具台账 | `47f2a810e80d48f09d78fe09d215a851` | `WFR-22ce700000f6c314a39d001cbca65d30` | search_fault_manual | 70 ms | 1 | TOOL_EMPTY | `NO_EVIDENCE` | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 路由决策 | `47f2a810e80d48f09d78fe09d215a851` | — | CLARIFY | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）；未覆盖：审批单／续跑任务／工单草稿／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 5｜TraceId `5826bfc6fa0d0c72722811aac2b5e85b`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `5826bfc6fa0d0c72722811aac2b5e85b` | `WFR-b29334a4b5c2ae0fdf7cf89d0d559c3b` | AUTHZ>AUDIT | 6 ms | 无序数轴 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `5826bfc6fa0d0c72722811aac2b5e85b` | `WFR-b29334a4b5c2ae0fdf7cf89d0d559c3b` | AUTHZ/GOVERNANCE | 4 ms | 1 | DENIED | `TOOL_DENIED_SCOPE` | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 主链步骤 | `5826bfc6fa0d0c72722811aac2b5e85b` | `WFR-b29334a4b5c2ae0fdf7cf89d0d559c3b` | AUDIT/GOVERNANCE | 2 ms | 2 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 状态机 | `5826bfc6fa0d0c72722811aac2b5e85b` | `WFR-b29334a4b5c2ae0fdf7cf89d0d559c3b` | AUDIT | 6 ms | 2 | FAILED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | obs-u1 | 测试夹具 |
| 工具台账 | `5826bfc6fa0d0c72722811aac2b5e85b` | `WFR-b29334a4b5c2ae0fdf7cf89d0d559c3b` | query_device_status | 1 ms | 1 | DENIED | `TOOL_DENIED_SCOPE` | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 路由决策 | `5826bfc6fa0d0c72722811aac2b5e85b` | — | DENY | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）；未覆盖：审批单／续跑任务／工单草稿／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 6｜TraceId `aedd428ab6762112cb00c797eb5aab8c`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `aedd428ab6762112cb00c797eb5aab8c` | `WFR-60ec03950eeb94e1396d3ef713a6133e` | AUTHZ>EMIT | 312 ms | 无序数轴 | GENERATION_FAILED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `aedd428ab6762112cb00c797eb5aab8c` | `WFR-60ec03950eeb94e1396d3ef713a6133e` | AUTHZ/GOVERNANCE | 7 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 主链步骤 | `aedd428ab6762112cb00c797eb5aab8c` | `WFR-60ec03950eeb94e1396d3ef713a6133e` | RETRIEVE/EVIDENCE_RETRIEVAL | 95 ms | 2 | TOOL_EMPTY | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 主链步骤 | `aedd428ab6762112cb00c797eb5aab8c` | `WFR-60ec03950eeb94e1396d3ef713a6133e` | EMIT/ANSWER_GENERATION | 210 ms | 3 | GENERATION_FAILED | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 状态机 | `aedd428ab6762112cb00c797eb5aab8c` | `WFR-60ec03950eeb94e1396d3ef713a6133e` | AUDIT | 312 ms | 3 | FAILED | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d77-obs | obs-u1 | 测试夹具 |
| 工具台账 | `aedd428ab6762112cb00c797eb5aab8c` | `WFR-60ec03950eeb94e1396d3ef713a6133e` | search_fault_manual | 95 ms | 2 | TOOL_ERROR | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 路由决策 | `aedd428ab6762112cb00c797eb5aab8c` | — | RAG_WITH_APPROVAL | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）；未覆盖：审批单／续跑任务／工单草稿／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 7｜TraceId `d31be777fcd7cfcb3a1838d336e4e038`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `d31be777fcd7cfcb3a1838d336e4e038` | `WFR-e0ba0b01e83376cca3652554fbfcee02` | AUTHZ>EMIT | 275 ms | 无序数轴 | REJECTED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `d31be777fcd7cfcb3a1838d336e4e038` | `WFR-e0ba0b01e83376cca3652554fbfcee02` | AUTHZ/GOVERNANCE | 5 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 主链步骤 | `d31be777fcd7cfcb3a1838d336e4e038` | `WFR-e0ba0b01e83376cca3652554fbfcee02` | CONTEXT_LOAD/EVIDENCE_RETRIEVAL | 120 ms | 2 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 主链步骤 | `d31be777fcd7cfcb3a1838d336e4e038` | `WFR-e0ba0b01e83376cca3652554fbfcee02` | EMIT/ANSWER_GENERATION | 150 ms | 3 | REJECTED | `APPROVAL_TICKET_EXPIRED` | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 状态机 | `d31be777fcd7cfcb3a1838d336e4e038` | `WFR-e0ba0b01e83376cca3652554fbfcee02` | AUDIT | 275 ms | 3 | EXPIRED | `APPROVAL_TICKET_EXPIRED` | 服务端可信 | 已脱敏 | two-fixture-d77-obs | obs-u1 | 测试夹具 |
| 审批单 | `d31be777fcd7cfcb3a1838d336e4e038` | — | TKT-d31be777 | 无耗时轴 | 无序数轴 | REJECTED | `APPROVAL_TICKET_EXPIRED` | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |
| 工单草稿 | `（经 draft_id 二跳）` | `WFR-e0ba0b01e83376cca3652554fbfcee02` | DR-d31be777 | 无耗时轴 | 无序数轴 | EMITTED | — | 服务端可信 | 已脱敏 | two-fixture-d77-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋审批单（直轴）＋工单草稿（二跳轴）；未覆盖：工具台账／路由决策／续跑任务／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

## 三、轨册（可观测落点的唯一权威）

| 轨 | 库面落点 | 关联轴 | 桥接键 | 耗时轴来源 | 序号轴来源 | 自带 user_id |
| --- | --- | --- | --- | --- | --- | --- |
| RUN（运行台账） | `two_workflow_run` | DIRECT | — | started_at→finished_at | 无序数轴 | 是 |
| STEP（主链步骤） | `two_mainline_step` | DIRECT | — | started_at→finished_at | step_seq | 否 |
| STATE（状态机） | `two_workflow_state` | DIRECT | — | started_at→updated_at（跨度） | step_seq | 是 |
| TOOL（工具台账） | `docs/temp_docs/D77/tool-ledger.jsonl（ToolCallLedgerEntry 21 列，权威源）＋tool-exec-record.jsonl（ToolExecutionRecord 15 分量，仅补 attempt_count）` | DIRECT | — | elapsedMillis（tool-ledger.jsonl 的 ToolCallLedgerEntry.elapsedMillis，R1 改权威源） | attemptCount（补充源 tool-exec-record.jsonl，权威源 21 列无重试计数） | 否 |
| ROUTE（路由决策） | `two_route_decision` | DIRECT | — | 无耗时轴 | 无序数轴 | 否 |
| APPROVAL（审批单） | `two_ticket_approval` | DIRECT | — | 无耗时轴 | 无序数轴 | 否 |
| RESUME（续跑任务） | `two_approval_resume_task` | DIRECT | — | claimed_at→finished_at | attempt_no | 否 |
| DRAFT（工单草稿） | `two_ticket_draft` | BRIDGE | `draft_id` | 无耗时轴 | 无序数轴 | 否 |
| RECOVERY（恢复尝试） | `two_workflow_recovery` | BRIDGE | `run_id` | 无耗时轴 | attempt_no | 否 |

- 轨数：9（直轴 7／二跳 2）
- 步骤名取值口径与状态轴权威枚举逐轨登记于 `ObservTrack`，本件不复述常量值
