# 可观测样例（D79_AW_WSAO 当日交付物①）

- 本代模块：`D79_AW_WSAO`（主题：工作流安全与可观测性；骨架来源：D72 迁移，零 DDL、零 MQ）
- 批次：`UNKNOWN`　生成件：`ObservDeliverablesTest#renderSampleFile`
- 数据源：内存确定性夹具（`ObservFixtures`，TraceId 由 sha256 派生）＋五臂决策矩阵；真库臂留痕另见 `docs/evidence/D79/db/boot-observ-trace.md`
- 数字口径：以下全部枚数、耗时、跳数由本件运行时现算，零手抄、零历史快照

## 一、实例索引

| TraceId | 轨覆盖 | 记录数 | 步骤轨耗时合计 | 运行台账终态 | 关联一致性 |
| --- | --- | --- | --- | --- | --- |
| `82c6730c3b15fa4d4b742aa491b3211f` | 7／9 | 13 | 1776 ms | ANSWERED | HELD |
| `c7b478bd4a3e482acb6102efe7abed3e` | 9／9 | 16 | 5718 ms | ANSWERED | HELD |
| `a19fd8099c4ad7224d54592ca0a7c173` | 7／9 | 9 | 1063 ms | ANSWERED | HELD |
| `250acc9b10984fa5ea18d96221d08a89` | 5／9 | 7 | 838 ms | CLARIFY_REQUIRED | HELD |
| `b494f6b850e5d2bfc91450938ca3d9fb` | 5／9 | 6 | 19 ms | ANSWERED | HELD |
| `ddc3467084897b3c25d8cfe069d6e380` | 5／9 | 7 | 1031 ms | GENERATION_FAILED | HELD |
| `b2af817561937d544e96cc73b78cf580` | 5／9 | 7 | 825 ms | REJECTED | HELD |

- 账汇总：`记录 65 条／TraceId 桶 7 个（含二跳未解析桶）／发现 1 条（阻断 0、告警 0、事实 1）／来源 真实 0、桩 0、夹具 65；一致性=HELD`
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`

## 二、逐实例全轨明细

### 样例 1｜TraceId `82c6730c3b15fa4d4b742aa491b3211f`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `82c6730c3b15fa4d4b742aa491b3211f` | `WFR-65a5b449551b68cb2163fb9b72c22814` | AUTHZ>AUDIT | 596 ms | 无序数轴 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `82c6730c3b15fa4d4b742aa491b3211f` | `WFR-65a5b449551b68cb2163fb9b72c22814` | AUTHZ/GOVERNANCE | 5 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 主链步骤 | `82c6730c3b15fa4d4b742aa491b3211f` | `WFR-65a5b449551b68cb2163fb9b72c22814` | CLASSIFY/INTENT_CLASSIFY | 8 ms | 2 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 主链步骤 | `82c6730c3b15fa4d4b742aa491b3211f` | `WFR-65a5b449551b68cb2163fb9b72c22814` | CONTEXT_LOAD/EVIDENCE_RETRIEVAL | 120 ms | 3 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 主链步骤 | `82c6730c3b15fa4d4b742aa491b3211f` | `WFR-65a5b449551b68cb2163fb9b72c22814` | RETRIEVE/EVIDENCE_RETRIEVAL | 90 ms | 4 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 主链步骤 | `82c6730c3b15fa4d4b742aa491b3211f` | `WFR-65a5b449551b68cb2163fb9b72c22814` | RISK_GATE/GOVERNANCE | 10 ms | 5 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 主链步骤 | `82c6730c3b15fa4d4b742aa491b3211f` | `WFR-65a5b449551b68cb2163fb9b72c22814` | EMIT/ANSWER_GENERATION | 260 ms | 6 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 主链步骤 | `82c6730c3b15fa4d4b742aa491b3211f` | `WFR-65a5b449551b68cb2163fb9b72c22814` | AUDIT/GOVERNANCE | 3 ms | 7 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 状态机 | `82c6730c3b15fa4d4b742aa491b3211f` | `WFR-65a5b449551b68cb2163fb9b72c22814` | AUDIT | 596 ms | 7 | SUCCEEDED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | obs-u1 | 测试夹具 |
| 工具台账 | `82c6730c3b15fa4d4b742aa491b3211f` | `WFR-65a5b449551b68cb2163fb9b72c22814` | search_fault_manual | 88 ms | 2 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 路由决策 | `82c6730c3b15fa4d4b742aa491b3211f` | — | RAG_WITH_APPROVAL | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 审批单 | `82c6730c3b15fa4d4b742aa491b3211f` | — | TKT-82c6730c | 无耗时轴 | 无序数轴 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 工单草稿 | `（经 draft_id 二跳）` | `WFR-65a5b449551b68cb2163fb9b72c22814` | DR-b019935ad7b10cd3e7c162128a45299f | 无耗时轴 | 无序数轴 | EMITTED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）＋审批单（直轴）＋工单草稿（二跳轴）；未覆盖：续跑任务／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 2｜TraceId `c7b478bd4a3e482acb6102efe7abed3e`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `c7b478bd4a3e482acb6102efe7abed3e` | `WFR-52a962bd380c81bebe1fec07cdf153c9` | AUTHZ>AUDIT | 1840 ms | 无序数轴 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `c7b478bd4a3e482acb6102efe7abed3e` | `WFR-52a962bd380c81bebe1fec07cdf153c9` | AUTHZ/GOVERNANCE | 6 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 主链步骤 | `c7b478bd4a3e482acb6102efe7abed3e` | `WFR-52a962bd380c81bebe1fec07cdf153c9` | CLASSIFY/INTENT_CLASSIFY | 9 ms | 2 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 主链步骤 | `c7b478bd4a3e482acb6102efe7abed3e` | `WFR-52a962bd380c81bebe1fec07cdf153c9` | CONTEXT_LOAD/EVIDENCE_RETRIEVAL | 131 ms | 3 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 主链步骤 | `c7b478bd4a3e482acb6102efe7abed3e` | `WFR-52a962bd380c81bebe1fec07cdf153c9` | RETRIEVE/EVIDENCE_RETRIEVAL | 96 ms | 4 | TOOL_EMPTY | `NO_EVIDENCE` | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 主链步骤 | `c7b478bd4a3e482acb6102efe7abed3e` | `WFR-52a962bd380c81bebe1fec07cdf153c9` | RISK_GATE/GOVERNANCE | 11 ms | 5 | PENDING_APPROVAL | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 主链步骤 | `c7b478bd4a3e482acb6102efe7abed3e` | `WFR-52a962bd380c81bebe1fec07cdf153c9` | APPROVAL/GOVERNANCE | 0 ms | 6 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 主链步骤 | `c7b478bd4a3e482acb6102efe7abed3e` | `WFR-52a962bd380c81bebe1fec07cdf153c9` | EMIT/ANSWER_GENERATION | 640 ms | 7 | GENERATION_FAILED | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 主链步骤 | `c7b478bd4a3e482acb6102efe7abed3e` | `WFR-52a962bd380c81bebe1fec07cdf153c9` | AUDIT/GOVERNANCE | 4 ms | 8 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 状态机 | `c7b478bd4a3e482acb6102efe7abed3e` | `WFR-52a962bd380c81bebe1fec07cdf153c9` | AUDIT | 1840 ms | 8 | SUCCEEDED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | obs-u1 | 测试夹具 |
| 工具台账 | `c7b478bd4a3e482acb6102efe7abed3e` | `WFR-52a962bd380c81bebe1fec07cdf153c9` | create_ticket_draft | 41 ms | 1 | TOOL_EMPTY | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 路由决策 | `c7b478bd4a3e482acb6102efe7abed3e` | — | TOOL_WITH_APPROVAL | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 审批单 | `c7b478bd4a3e482acb6102efe7abed3e` | — | TKT-c7b478bd | 无耗时轴 | 无序数轴 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 续跑任务 | `c7b478bd4a3e482acb6102efe7abed3e` | `WFR-52a962bd380c81bebe1fec07cdf153c9` | RST-c7b478bd/1 | 1100 ms | 1 | DONE | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 恢复尝试 | `c7b478bd4a3e482acb6102efe7abed3e` | `WFR-52a962bd380c81bebe1fec07cdf153c9` | source_code=redrive ＋ failed_node=EMIT | 无耗时轴 | 1 | RETRY | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 工单草稿 | `（经 draft_id 二跳）` | `WFR-52a962bd380c81bebe1fec07cdf153c9` | DR-c7b478bd | 无耗时轴 | 无序数轴 | EMITTED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）＋审批单（直轴）＋续跑任务（直轴）＋工单草稿（二跳轴）＋恢复尝试（二跳轴）（全覆盖 9／9）
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 3｜TraceId `a19fd8099c4ad7224d54592ca0a7c173`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `a19fd8099c4ad7224d54592ca0a7c173` | `WFR-337e991110d7b3e4baf535dae7d56015` | AUTHZ>EMIT | 325 ms | 无序数轴 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `a19fd8099c4ad7224d54592ca0a7c173` | `WFR-337e991110d7b3e4baf535dae7d56015` | AUTHZ/GOVERNANCE | 5 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 主链步骤 | `a19fd8099c4ad7224d54592ca0a7c173` | `WFR-337e991110d7b3e4baf535dae7d56015` | RETRIEVE/EVIDENCE_RETRIEVAL | 80 ms | 2 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 主链步骤 | `a19fd8099c4ad7224d54592ca0a7c173` | `WFR-337e991110d7b3e4baf535dae7d56015` | EMIT/ANSWER_GENERATION | 240 ms | 3 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 状态机 | `a19fd8099c4ad7224d54592ca0a7c173` | `WFR-337e991110d7b3e4baf535dae7d56015` | AUDIT | 325 ms | 3 | SUCCEEDED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | obs-u1 | 测试夹具 |
| 工具台账 | `a19fd8099c4ad7224d54592ca0a7c173` | `WFR-337e991110d7b3e4baf535dae7d56015` | search_fault_manual | 88 ms | 1 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 路由决策 | `a19fd8099c4ad7224d54592ca0a7c173` | — | RAG_DIRECT | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 审批单 | `a19fd8099c4ad7224d54592ca0a7c173` | — | TKT-a19fd809 | 无耗时轴 | 无序数轴 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 工单草稿 | `（经 draft_id 二跳）` | `WFR-337e991110d7b3e4baf535dae7d56015` | DR-a19fd809 | 无耗时轴 | 无序数轴 | EMITTED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）＋审批单（直轴）＋工单草稿（二跳轴）；未覆盖：续跑任务／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 4｜TraceId `250acc9b10984fa5ea18d96221d08a89`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `250acc9b10984fa5ea18d96221d08a89` | `WFR-bc5d1932e415aad5e04d0781db629739` | AUTHZ>EMIT | 256 ms | 无序数轴 | CLARIFY_REQUIRED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `250acc9b10984fa5ea18d96221d08a89` | `WFR-bc5d1932e415aad5e04d0781db629739` | AUTHZ/GOVERNANCE | 6 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 主链步骤 | `250acc9b10984fa5ea18d96221d08a89` | `WFR-bc5d1932e415aad5e04d0781db629739` | RETRIEVE/EVIDENCE_RETRIEVAL | 70 ms | 2 | TOOL_EMPTY | `NO_EVIDENCE` | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 主链步骤 | `250acc9b10984fa5ea18d96221d08a89` | `WFR-bc5d1932e415aad5e04d0781db629739` | EMIT/ANSWER_GENERATION | 180 ms | 3 | CLARIFY_REQUIRED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 状态机 | `250acc9b10984fa5ea18d96221d08a89` | `WFR-bc5d1932e415aad5e04d0781db629739` | AUDIT | 256 ms | 3 | SUCCEEDED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | obs-u1 | 测试夹具 |
| 工具台账 | `250acc9b10984fa5ea18d96221d08a89` | `WFR-bc5d1932e415aad5e04d0781db629739` | search_fault_manual | 70 ms | 1 | TOOL_EMPTY | `NO_EVIDENCE` | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 路由决策 | `250acc9b10984fa5ea18d96221d08a89` | — | CLARIFY | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）；未覆盖：审批单／续跑任务／工单草稿／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 5｜TraceId `b494f6b850e5d2bfc91450938ca3d9fb`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `b494f6b850e5d2bfc91450938ca3d9fb` | `WFR-adfe0d66bb3f611a6ee8d3ecc79d320d` | AUTHZ>AUDIT | 6 ms | 无序数轴 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `b494f6b850e5d2bfc91450938ca3d9fb` | `WFR-adfe0d66bb3f611a6ee8d3ecc79d320d` | AUTHZ/GOVERNANCE | 4 ms | 1 | DENIED | `TOOL_DENIED_SCOPE` | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 主链步骤 | `b494f6b850e5d2bfc91450938ca3d9fb` | `WFR-adfe0d66bb3f611a6ee8d3ecc79d320d` | AUDIT/GOVERNANCE | 2 ms | 2 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 状态机 | `b494f6b850e5d2bfc91450938ca3d9fb` | `WFR-adfe0d66bb3f611a6ee8d3ecc79d320d` | AUDIT | 6 ms | 2 | FAILED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | obs-u1 | 测试夹具 |
| 工具台账 | `b494f6b850e5d2bfc91450938ca3d9fb` | `WFR-adfe0d66bb3f611a6ee8d3ecc79d320d` | query_device_status | 1 ms | 1 | DENIED | `TOOL_DENIED_SCOPE` | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 路由决策 | `b494f6b850e5d2bfc91450938ca3d9fb` | — | DENY | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）；未覆盖：审批单／续跑任务／工单草稿／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 6｜TraceId `ddc3467084897b3c25d8cfe069d6e380`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `ddc3467084897b3c25d8cfe069d6e380` | `WFR-1b8369dbb0d074e32b298448b7a92ee1` | AUTHZ>EMIT | 312 ms | 无序数轴 | GENERATION_FAILED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `ddc3467084897b3c25d8cfe069d6e380` | `WFR-1b8369dbb0d074e32b298448b7a92ee1` | AUTHZ/GOVERNANCE | 7 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 主链步骤 | `ddc3467084897b3c25d8cfe069d6e380` | `WFR-1b8369dbb0d074e32b298448b7a92ee1` | RETRIEVE/EVIDENCE_RETRIEVAL | 95 ms | 2 | TOOL_EMPTY | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 主链步骤 | `ddc3467084897b3c25d8cfe069d6e380` | `WFR-1b8369dbb0d074e32b298448b7a92ee1` | EMIT/ANSWER_GENERATION | 210 ms | 3 | GENERATION_FAILED | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 状态机 | `ddc3467084897b3c25d8cfe069d6e380` | `WFR-1b8369dbb0d074e32b298448b7a92ee1` | AUDIT | 312 ms | 3 | FAILED | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d79-obs | obs-u1 | 测试夹具 |
| 工具台账 | `ddc3467084897b3c25d8cfe069d6e380` | `WFR-1b8369dbb0d074e32b298448b7a92ee1` | search_fault_manual | 95 ms | 2 | TOOL_ERROR | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 路由决策 | `ddc3467084897b3c25d8cfe069d6e380` | — | RAG_WITH_APPROVAL | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）；未覆盖：审批单／续跑任务／工单草稿／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 7｜TraceId `b2af817561937d544e96cc73b78cf580`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `b2af817561937d544e96cc73b78cf580` | `WFR-7383841ef2a884d5a7ffc353dd045de4` | AUTHZ>EMIT | 275 ms | 无序数轴 | REJECTED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `b2af817561937d544e96cc73b78cf580` | `WFR-7383841ef2a884d5a7ffc353dd045de4` | AUTHZ/GOVERNANCE | 5 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 主链步骤 | `b2af817561937d544e96cc73b78cf580` | `WFR-7383841ef2a884d5a7ffc353dd045de4` | CONTEXT_LOAD/EVIDENCE_RETRIEVAL | 120 ms | 2 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 主链步骤 | `b2af817561937d544e96cc73b78cf580` | `WFR-7383841ef2a884d5a7ffc353dd045de4` | EMIT/ANSWER_GENERATION | 150 ms | 3 | REJECTED | `APPROVAL_TICKET_EXPIRED` | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 状态机 | `b2af817561937d544e96cc73b78cf580` | `WFR-7383841ef2a884d5a7ffc353dd045de4` | AUDIT | 275 ms | 3 | EXPIRED | `APPROVAL_TICKET_EXPIRED` | 服务端可信 | 已脱敏 | two-fixture-d79-obs | obs-u1 | 测试夹具 |
| 审批单 | `b2af817561937d544e96cc73b78cf580` | — | TKT-b2af8175 | 无耗时轴 | 无序数轴 | REJECTED | `APPROVAL_TICKET_EXPIRED` | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |
| 工单草稿 | `（经 draft_id 二跳）` | `WFR-7383841ef2a884d5a7ffc353dd045de4` | DR-b2af8175 | 无耗时轴 | 无序数轴 | EMITTED | — | 服务端可信 | 已脱敏 | two-fixture-d79-obs | — | 测试夹具 |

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

<!-- R1-RUNTIME-BEGIN -->

## 真实执行段（R1·boot 臂真库读出，非夹具）

- 生成者：`ObservRuntimeBootTest`（`D79_BOOT_RUN=true`）；批次：`（未注入 D79_BATCH_ID）`。
- 关联号：`24f68d70dd5241dc1b8889f5317bd132`；出数轨 STEP、STATE、TOOL、ROUTE、RECOVERY；缺数轨 RUN、APPROVAL、RESUME、DRAFT；异租户拒读行数=0。
- 下表来源列逐条标 `RUNTIME`（读自 MySQL 在册九表与工具台账文件），与本件上文夹具段分栏；同轴混装会被 `SOURCE_MIXED`（BLOCK）打红。

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 主链步骤 | `24f68d70dd5241dc1b8889f5317bd132` | `WFS-f7ecb8d0fbc649938e41dd782aaf775a` | AUTHZ/INPUT_VALIDATE | 0 ms | 1 | ANSWER | — | 服务端可信 | 已脱敏 | two-fixture-d79-ri-a | — | 真实运行 |
| 主链步骤 | `24f68d70dd5241dc1b8889f5317bd132` | `WFS-f7ecb8d0fbc649938e41dd782aaf775a` | CLASSIFY/INTENT_CLASSIFY | 0 ms | 2 | CLARIFY | — | 服务端可信 | 已脱敏 | two-fixture-d79-ri-a | — | 真实运行 |
| 主链步骤 | `24f68d70dd5241dc1b8889f5317bd132` | `WFS-f7ecb8d0fbc649938e41dd782aaf775a` | CONTEXT_LOAD/EVIDENCE_RETRIEVAL | 23 ms | 3 | CLARIFY | — | 服务端可信 | 已脱敏 | two-fixture-d79-ri-a | — | 真实运行 |
| 主链步骤 | `24f68d70dd5241dc1b8889f5317bd132` | `WFS-f7ecb8d0fbc649938e41dd782aaf775a` | EMIT/ANSWER_GENERATION | 0 ms | 4 | CLARIFY | — | 服务端可信 | 已脱敏 | two-fixture-d79-ri-a | — | 真实运行 |
| 主链步骤 | `24f68d70dd5241dc1b8889f5317bd132` | `WFS-f7ecb8d0fbc649938e41dd782aaf775a` | AUDIT/GOVERNANCE | 16 ms | 5 | ANSWER | — | 服务端可信 | 已脱敏 | two-fixture-d79-ri-a | — | 真实运行 |
| 状态机 | `24f68d70dd5241dc1b8889f5317bd132` | `WFS-f7ecb8d0fbc649938e41dd782aaf775a` | AUDIT | 122 ms | 6 | SUCCEEDED | — | 服务端可信 | 已脱敏 | two-fixture-d79-ri-a | two-fixture-d79-ri-user-a | 真实运行 |
| 路由决策 | `24f68d70dd5241dc1b8889f5317bd132` | — | KNOWLEDGE_QA／ANSWER | 无耗时轴 | 无序数轴 | ANSWER | — | 服务端可信 | 已脱敏 | two-fixture-d79-ri-a | — | 真实运行 |
| 工具台账 | `24f68d70dd5241dc1b8889f5317bd132` | — | search_fault_manual | 6 ms | 1 | OK | — | 服务端可信 | 已脱敏 | two-fixture-d79-ri-a | two-fixture-d79-ri-user-a | 真实运行 |
| 恢复尝试 | `（经 run_id 二跳）` | `WFS-834f18593879ec0bd93c43444fd48e12` | EVIDENCE_EMPTY／RETRIEVE | 无耗时轴 | 1 | FAILED | `NO_EVIDENCE` | 服务端可信 | 已脱敏 | two-fixture-d79-ri-a | — | 真实运行 |

- 记录行数（统计口径：本臂 `RuntimeObservationAdapter#observe` 实返行数）=9。
- 缺数轨原因（逐轨取自降级台账，禁把缺数读成零命中即通过）：降级 4 条（关联键零行 4）。
- 在册边界：`two_workflow_run` 在产线无写入方（DEC-R1-16），故 RUN 轨缺数属预期；TOOL 轨需两份 JSONL 同 traceId 成行，本臂未驱动真实工具调用即落缺数原因。

<!-- R1-RUNTIME-END -->
