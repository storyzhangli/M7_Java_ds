# 可观测样例（D76_AW_WSAO 当日交付物①）

- 本代模块：`D76_AW_WSAO`（主题：工作流安全与可观测性；骨架来源：D72 迁移，零 DDL、零 MQ）
- 批次：`D76-R2-full-r2`　生成件：`ObservDeliverablesTest#renderSampleFile`
- 数据源：内存确定性夹具（`ObservFixtures`，TraceId 由 sha256 派生）＋五臂决策矩阵；真库臂留痕另见 `docs/evidence/D76/db/boot-observ-trace.md`
- 数字口径：以下全部枚数、耗时、跳数由本件运行时现算，零手抄、零历史快照

## 一、实例索引

| TraceId | 轨覆盖 | 记录数 | 步骤轨耗时合计 | 运行台账终态 | 关联一致性 |
| --- | --- | --- | --- | --- | --- |
| `68ce3e59b18c7f0275649b081a0f912e` | 7／9 | 13 | 1776 ms | ANSWERED | HELD |
| `ced7589501708a85f80dd41e7c241fae` | 9／9 | 16 | 5718 ms | ANSWERED | HELD |
| `80ebf18e484388b5f4d0370733a7f8dd` | 7／9 | 9 | 1063 ms | ANSWERED | HELD |
| `a80f73659090800be1f1e5eb7240902c` | 5／9 | 7 | 838 ms | CLARIFY_REQUIRED | HELD |
| `a77f2dc50aee12664400f419353eb6c4` | 5／9 | 6 | 19 ms | ANSWERED | HELD |
| `303239f430c50b666b69ac4ad2e50365` | 5／9 | 7 | 1031 ms | GENERATION_FAILED | HELD |
| `8a66cbd4a34720d5dba9186309108e80` | 5／9 | 7 | 825 ms | REJECTED | HELD |

- 账汇总：`记录 65 条／TraceId 桶 7 个（含二跳未解析桶）／发现 1 条（阻断 0、告警 0、事实 1）／来源 真实 0、桩 0、夹具 65；一致性=HELD`
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`

## 二、逐实例全轨明细

### 样例 1｜TraceId `68ce3e59b18c7f0275649b081a0f912e`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `68ce3e59b18c7f0275649b081a0f912e` | `WFR-db8cab4bec96152934159a360abdf045` | AUTHZ>AUDIT | 596 ms | 无序数轴 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `68ce3e59b18c7f0275649b081a0f912e` | `WFR-db8cab4bec96152934159a360abdf045` | AUTHZ/GOVERNANCE | 5 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 主链步骤 | `68ce3e59b18c7f0275649b081a0f912e` | `WFR-db8cab4bec96152934159a360abdf045` | CLASSIFY/INTENT_CLASSIFY | 8 ms | 2 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 主链步骤 | `68ce3e59b18c7f0275649b081a0f912e` | `WFR-db8cab4bec96152934159a360abdf045` | CONTEXT_LOAD/EVIDENCE_RETRIEVAL | 120 ms | 3 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 主链步骤 | `68ce3e59b18c7f0275649b081a0f912e` | `WFR-db8cab4bec96152934159a360abdf045` | RETRIEVE/EVIDENCE_RETRIEVAL | 90 ms | 4 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 主链步骤 | `68ce3e59b18c7f0275649b081a0f912e` | `WFR-db8cab4bec96152934159a360abdf045` | RISK_GATE/GOVERNANCE | 10 ms | 5 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 主链步骤 | `68ce3e59b18c7f0275649b081a0f912e` | `WFR-db8cab4bec96152934159a360abdf045` | EMIT/ANSWER_GENERATION | 260 ms | 6 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 主链步骤 | `68ce3e59b18c7f0275649b081a0f912e` | `WFR-db8cab4bec96152934159a360abdf045` | AUDIT/GOVERNANCE | 3 ms | 7 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 状态机 | `68ce3e59b18c7f0275649b081a0f912e` | `WFR-db8cab4bec96152934159a360abdf045` | AUDIT | 596 ms | 7 | SUCCEEDED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | obs-u1 | 测试夹具 |
| 工具台账 | `68ce3e59b18c7f0275649b081a0f912e` | `WFR-db8cab4bec96152934159a360abdf045` | search_fault_manual | 88 ms | 2 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 路由决策 | `68ce3e59b18c7f0275649b081a0f912e` | — | RAG_WITH_APPROVAL | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 审批单 | `68ce3e59b18c7f0275649b081a0f912e` | — | TKT-68ce3e59 | 无耗时轴 | 无序数轴 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 工单草稿 | `（经 draft_id 二跳）` | `WFR-db8cab4bec96152934159a360abdf045` | DR-0dcc065d5db5480cedca5ca62cdf47fe | 无耗时轴 | 无序数轴 | EMITTED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）＋审批单（直轴）＋工单草稿（二跳轴）；未覆盖：续跑任务／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 2｜TraceId `ced7589501708a85f80dd41e7c241fae`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `ced7589501708a85f80dd41e7c241fae` | `WFR-d1b3543825d7b1432f36f89035bee5cb` | AUTHZ>AUDIT | 1840 ms | 无序数轴 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `ced7589501708a85f80dd41e7c241fae` | `WFR-d1b3543825d7b1432f36f89035bee5cb` | AUTHZ/GOVERNANCE | 6 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 主链步骤 | `ced7589501708a85f80dd41e7c241fae` | `WFR-d1b3543825d7b1432f36f89035bee5cb` | CLASSIFY/INTENT_CLASSIFY | 9 ms | 2 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 主链步骤 | `ced7589501708a85f80dd41e7c241fae` | `WFR-d1b3543825d7b1432f36f89035bee5cb` | CONTEXT_LOAD/EVIDENCE_RETRIEVAL | 131 ms | 3 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 主链步骤 | `ced7589501708a85f80dd41e7c241fae` | `WFR-d1b3543825d7b1432f36f89035bee5cb` | RETRIEVE/EVIDENCE_RETRIEVAL | 96 ms | 4 | TOOL_EMPTY | `NO_EVIDENCE` | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 主链步骤 | `ced7589501708a85f80dd41e7c241fae` | `WFR-d1b3543825d7b1432f36f89035bee5cb` | RISK_GATE/GOVERNANCE | 11 ms | 5 | PENDING_APPROVAL | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 主链步骤 | `ced7589501708a85f80dd41e7c241fae` | `WFR-d1b3543825d7b1432f36f89035bee5cb` | APPROVAL/GOVERNANCE | 0 ms | 6 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 主链步骤 | `ced7589501708a85f80dd41e7c241fae` | `WFR-d1b3543825d7b1432f36f89035bee5cb` | EMIT/ANSWER_GENERATION | 640 ms | 7 | GENERATION_FAILED | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 主链步骤 | `ced7589501708a85f80dd41e7c241fae` | `WFR-d1b3543825d7b1432f36f89035bee5cb` | AUDIT/GOVERNANCE | 4 ms | 8 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 状态机 | `ced7589501708a85f80dd41e7c241fae` | `WFR-d1b3543825d7b1432f36f89035bee5cb` | AUDIT | 1840 ms | 8 | SUCCEEDED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | obs-u1 | 测试夹具 |
| 工具台账 | `ced7589501708a85f80dd41e7c241fae` | `WFR-d1b3543825d7b1432f36f89035bee5cb` | create_ticket_draft | 41 ms | 1 | TOOL_EMPTY | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 路由决策 | `ced7589501708a85f80dd41e7c241fae` | — | TOOL_WITH_APPROVAL | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 审批单 | `ced7589501708a85f80dd41e7c241fae` | — | TKT-ced75895 | 无耗时轴 | 无序数轴 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 续跑任务 | `ced7589501708a85f80dd41e7c241fae` | `WFR-d1b3543825d7b1432f36f89035bee5cb` | RST-ced75895/1 | 1100 ms | 1 | DONE | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 恢复尝试 | `ced7589501708a85f80dd41e7c241fae` | `WFR-d1b3543825d7b1432f36f89035bee5cb` | source_code=redrive ＋ failed_node=EMIT | 无耗时轴 | 1 | RETRY | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 工单草稿 | `（经 draft_id 二跳）` | `WFR-d1b3543825d7b1432f36f89035bee5cb` | DR-ced75895 | 无耗时轴 | 无序数轴 | EMITTED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）＋审批单（直轴）＋续跑任务（直轴）＋工单草稿（二跳轴）＋恢复尝试（二跳轴）（全覆盖 9／9）
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 3｜TraceId `80ebf18e484388b5f4d0370733a7f8dd`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `80ebf18e484388b5f4d0370733a7f8dd` | `WFR-3ffd38d1117a414ede14585a6a453aa5` | AUTHZ>EMIT | 325 ms | 无序数轴 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `80ebf18e484388b5f4d0370733a7f8dd` | `WFR-3ffd38d1117a414ede14585a6a453aa5` | AUTHZ/GOVERNANCE | 5 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 主链步骤 | `80ebf18e484388b5f4d0370733a7f8dd` | `WFR-3ffd38d1117a414ede14585a6a453aa5` | RETRIEVE/EVIDENCE_RETRIEVAL | 80 ms | 2 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 主链步骤 | `80ebf18e484388b5f4d0370733a7f8dd` | `WFR-3ffd38d1117a414ede14585a6a453aa5` | EMIT/ANSWER_GENERATION | 240 ms | 3 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 状态机 | `80ebf18e484388b5f4d0370733a7f8dd` | `WFR-3ffd38d1117a414ede14585a6a453aa5` | AUDIT | 325 ms | 3 | SUCCEEDED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | obs-u1 | 测试夹具 |
| 工具台账 | `80ebf18e484388b5f4d0370733a7f8dd` | `WFR-3ffd38d1117a414ede14585a6a453aa5` | search_fault_manual | 88 ms | 1 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 路由决策 | `80ebf18e484388b5f4d0370733a7f8dd` | — | RAG_DIRECT | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 审批单 | `80ebf18e484388b5f4d0370733a7f8dd` | — | TKT-80ebf18e | 无耗时轴 | 无序数轴 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 工单草稿 | `（经 draft_id 二跳）` | `WFR-3ffd38d1117a414ede14585a6a453aa5` | DR-80ebf18e | 无耗时轴 | 无序数轴 | EMITTED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）＋审批单（直轴）＋工单草稿（二跳轴）；未覆盖：续跑任务／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 4｜TraceId `a80f73659090800be1f1e5eb7240902c`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `a80f73659090800be1f1e5eb7240902c` | `WFR-ce1a2c1710d69120a8e80539fb1082c9` | AUTHZ>EMIT | 256 ms | 无序数轴 | CLARIFY_REQUIRED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `a80f73659090800be1f1e5eb7240902c` | `WFR-ce1a2c1710d69120a8e80539fb1082c9` | AUTHZ/GOVERNANCE | 6 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 主链步骤 | `a80f73659090800be1f1e5eb7240902c` | `WFR-ce1a2c1710d69120a8e80539fb1082c9` | RETRIEVE/EVIDENCE_RETRIEVAL | 70 ms | 2 | TOOL_EMPTY | `NO_EVIDENCE` | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 主链步骤 | `a80f73659090800be1f1e5eb7240902c` | `WFR-ce1a2c1710d69120a8e80539fb1082c9` | EMIT/ANSWER_GENERATION | 180 ms | 3 | CLARIFY_REQUIRED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 状态机 | `a80f73659090800be1f1e5eb7240902c` | `WFR-ce1a2c1710d69120a8e80539fb1082c9` | AUDIT | 256 ms | 3 | SUCCEEDED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | obs-u1 | 测试夹具 |
| 工具台账 | `a80f73659090800be1f1e5eb7240902c` | `WFR-ce1a2c1710d69120a8e80539fb1082c9` | search_fault_manual | 70 ms | 1 | TOOL_EMPTY | `NO_EVIDENCE` | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 路由决策 | `a80f73659090800be1f1e5eb7240902c` | — | CLARIFY | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）；未覆盖：审批单／续跑任务／工单草稿／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 5｜TraceId `a77f2dc50aee12664400f419353eb6c4`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `a77f2dc50aee12664400f419353eb6c4` | `WFR-1f87d9ec42a33b39ecdb0e91493f8c2b` | AUTHZ>AUDIT | 6 ms | 无序数轴 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `a77f2dc50aee12664400f419353eb6c4` | `WFR-1f87d9ec42a33b39ecdb0e91493f8c2b` | AUTHZ/GOVERNANCE | 4 ms | 1 | DENIED | `TOOL_DENIED_SCOPE` | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 主链步骤 | `a77f2dc50aee12664400f419353eb6c4` | `WFR-1f87d9ec42a33b39ecdb0e91493f8c2b` | AUDIT/GOVERNANCE | 2 ms | 2 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 状态机 | `a77f2dc50aee12664400f419353eb6c4` | `WFR-1f87d9ec42a33b39ecdb0e91493f8c2b` | AUDIT | 6 ms | 2 | FAILED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | obs-u1 | 测试夹具 |
| 工具台账 | `a77f2dc50aee12664400f419353eb6c4` | `WFR-1f87d9ec42a33b39ecdb0e91493f8c2b` | query_device_status | 1 ms | 1 | DENIED | `TOOL_DENIED_SCOPE` | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 路由决策 | `a77f2dc50aee12664400f419353eb6c4` | — | DENY | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）；未覆盖：审批单／续跑任务／工单草稿／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 6｜TraceId `303239f430c50b666b69ac4ad2e50365`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `303239f430c50b666b69ac4ad2e50365` | `WFR-54f7953b7c62cf3c6d09bcab2e74ff15` | AUTHZ>EMIT | 312 ms | 无序数轴 | GENERATION_FAILED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `303239f430c50b666b69ac4ad2e50365` | `WFR-54f7953b7c62cf3c6d09bcab2e74ff15` | AUTHZ/GOVERNANCE | 7 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 主链步骤 | `303239f430c50b666b69ac4ad2e50365` | `WFR-54f7953b7c62cf3c6d09bcab2e74ff15` | RETRIEVE/EVIDENCE_RETRIEVAL | 95 ms | 2 | TOOL_EMPTY | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 主链步骤 | `303239f430c50b666b69ac4ad2e50365` | `WFR-54f7953b7c62cf3c6d09bcab2e74ff15` | EMIT/ANSWER_GENERATION | 210 ms | 3 | GENERATION_FAILED | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 状态机 | `303239f430c50b666b69ac4ad2e50365` | `WFR-54f7953b7c62cf3c6d09bcab2e74ff15` | AUDIT | 312 ms | 3 | FAILED | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d76-obs | obs-u1 | 测试夹具 |
| 工具台账 | `303239f430c50b666b69ac4ad2e50365` | `WFR-54f7953b7c62cf3c6d09bcab2e74ff15` | search_fault_manual | 95 ms | 2 | TOOL_ERROR | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 路由决策 | `303239f430c50b666b69ac4ad2e50365` | — | RAG_WITH_APPROVAL | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）；未覆盖：审批单／续跑任务／工单草稿／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 7｜TraceId `8a66cbd4a34720d5dba9186309108e80`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `8a66cbd4a34720d5dba9186309108e80` | `WFR-506398c5eead749a7444a9abf8ad0dbb` | AUTHZ>EMIT | 275 ms | 无序数轴 | REJECTED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `8a66cbd4a34720d5dba9186309108e80` | `WFR-506398c5eead749a7444a9abf8ad0dbb` | AUTHZ/GOVERNANCE | 5 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 主链步骤 | `8a66cbd4a34720d5dba9186309108e80` | `WFR-506398c5eead749a7444a9abf8ad0dbb` | CONTEXT_LOAD/EVIDENCE_RETRIEVAL | 120 ms | 2 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 主链步骤 | `8a66cbd4a34720d5dba9186309108e80` | `WFR-506398c5eead749a7444a9abf8ad0dbb` | EMIT/ANSWER_GENERATION | 150 ms | 3 | REJECTED | `APPROVAL_TICKET_EXPIRED` | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 状态机 | `8a66cbd4a34720d5dba9186309108e80` | `WFR-506398c5eead749a7444a9abf8ad0dbb` | AUDIT | 275 ms | 3 | EXPIRED | `APPROVAL_TICKET_EXPIRED` | 服务端可信 | 已脱敏 | two-fixture-d76-obs | obs-u1 | 测试夹具 |
| 审批单 | `8a66cbd4a34720d5dba9186309108e80` | — | TKT-8a66cbd4 | 无耗时轴 | 无序数轴 | REJECTED | `APPROVAL_TICKET_EXPIRED` | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |
| 工单草稿 | `（经 draft_id 二跳）` | `WFR-506398c5eead749a7444a9abf8ad0dbb` | DR-8a66cbd4 | 无耗时轴 | 无序数轴 | EMITTED | — | 服务端可信 | 已脱敏 | two-fixture-d76-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋审批单（直轴）＋工单草稿（二跳轴）；未覆盖：工具台账／路由决策／续跑任务／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

## 三、轨册（可观测落点的唯一权威）

| 轨 | 库面落点 | 关联轴 | 桥接键 | 耗时轴来源 | 序号轴来源 | 自带 user_id |
| --- | --- | --- | --- | --- | --- | --- |
| RUN（运行台账） | `two_workflow_run` | DIRECT | — | started_at→finished_at | 无序数轴 | 是 |
| STEP（主链步骤） | `two_mainline_step` | DIRECT | — | started_at→finished_at | step_seq | 否 |
| STATE（状态机） | `two_workflow_state` | DIRECT | — | started_at→updated_at（跨度） | step_seq | 是 |
| TOOL（工具台账） | `docs/temp_docs/D76/tool-ledger.jsonl（ToolCallLedgerEntry 21 列，权威源）＋tool-exec-record.jsonl（ToolExecutionRecord 15 分量，仅补 attempt_count）` | DIRECT | — | elapsedMillis（tool-ledger.jsonl 的 ToolCallLedgerEntry.elapsedMillis，R1 改权威源） | attemptCount（补充源 tool-exec-record.jsonl，权威源 21 列无重试计数） | 否 |
| ROUTE（路由决策） | `two_route_decision` | DIRECT | — | 无耗时轴 | 无序数轴 | 否 |
| APPROVAL（审批单） | `two_ticket_approval` | DIRECT | — | 无耗时轴 | 无序数轴 | 否 |
| RESUME（续跑任务） | `two_approval_resume_task` | DIRECT | — | claimed_at→finished_at | attempt_no | 否 |
| DRAFT（工单草稿） | `two_ticket_draft` | BRIDGE | `draft_id` | 无耗时轴 | 无序数轴 | 否 |
| RECOVERY（恢复尝试） | `two_workflow_recovery` | BRIDGE | `run_id` | 无耗时轴 | attempt_no | 否 |

- 轨数：9（直轴 7／二跳 2）
- 步骤名取值口径与状态轴权威枚举逐轨登记于 `ObservTrack`，本件不复述常量值

<!-- R1-RUNTIME-BEGIN -->

## 真实执行段（R1·boot 臂真库读出，非夹具）

- 生成者：`ObservRuntimeBootTest`（`D76_BOOT_RUN=true`）；批次：`D76-R2-full-r2`。
- 关联号：`33568dc6eac5674e613221e522dfd1c4`；出数轨 STEP、STATE、TOOL、ROUTE、RECOVERY；缺数轨 RUN、APPROVAL、RESUME、DRAFT；异租户拒读行数=0。
- 下表来源列逐条标 `RUNTIME`（读自 MySQL 在册九表与工具台账文件），与本件上文夹具段分栏；同轴混装会被 `SOURCE_MIXED`（BLOCK）打红。

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 主链步骤 | `33568dc6eac5674e613221e522dfd1c4` | `WFS-fa27ebd12cd745c1b0deaf132828a20a` | AUTHZ/INPUT_VALIDATE | 2 ms | 1 | ANSWER | — | 服务端可信 | 已脱敏 | two-fixture-d76-ri-a | — | 真实运行 |
| 主链步骤 | `33568dc6eac5674e613221e522dfd1c4` | `WFS-fa27ebd12cd745c1b0deaf132828a20a` | CLASSIFY/INTENT_CLASSIFY | 2 ms | 2 | CLARIFY | — | 服务端可信 | 已脱敏 | two-fixture-d76-ri-a | — | 真实运行 |
| 主链步骤 | `33568dc6eac5674e613221e522dfd1c4` | `WFS-fa27ebd12cd745c1b0deaf132828a20a` | CONTEXT_LOAD/EVIDENCE_RETRIEVAL | 182 ms | 3 | CLARIFY | — | 服务端可信 | 已脱敏 | two-fixture-d76-ri-a | — | 真实运行 |
| 主链步骤 | `33568dc6eac5674e613221e522dfd1c4` | `WFS-fa27ebd12cd745c1b0deaf132828a20a` | EMIT/ANSWER_GENERATION | 0 ms | 4 | CLARIFY | — | 服务端可信 | 已脱敏 | two-fixture-d76-ri-a | — | 真实运行 |
| 主链步骤 | `33568dc6eac5674e613221e522dfd1c4` | `WFS-fa27ebd12cd745c1b0deaf132828a20a` | AUDIT/GOVERNANCE | 17 ms | 5 | ANSWER | — | 服务端可信 | 已脱敏 | two-fixture-d76-ri-a | — | 真实运行 |
| 状态机 | `33568dc6eac5674e613221e522dfd1c4` | `WFS-fa27ebd12cd745c1b0deaf132828a20a` | AUDIT | 278 ms | 6 | SUCCEEDED | — | 服务端可信 | 已脱敏 | two-fixture-d76-ri-a | two-fixture-d76-ri-user-a | 真实运行 |
| 路由决策 | `33568dc6eac5674e613221e522dfd1c4` | — | KNOWLEDGE_QA／ANSWER | 无耗时轴 | 无序数轴 | ANSWER | — | 服务端可信 | 已脱敏 | two-fixture-d76-ri-a | — | 真实运行 |
| 工具台账 | `33568dc6eac5674e613221e522dfd1c4` | — | search_fault_manual | 26 ms | 1 | OK | — | 服务端可信 | 已脱敏 | two-fixture-d76-ri-a | two-fixture-d76-ri-user-a | 真实运行 |
| 恢复尝试 | `（经 run_id 二跳）` | `WFS-5747e93981e09bb23acfb8cefc133c26` | EVIDENCE_EMPTY／RETRIEVE | 无耗时轴 | 1 | FAILED | `NO_EVIDENCE` | 服务端可信 | 已脱敏 | two-fixture-d76-ri-a | — | 真实运行 |

- 记录行数（统计口径：本臂 `RuntimeObservationAdapter#observe` 实返行数）=9。
- 缺数轨原因（逐轨取自降级台账，禁把缺数读成零命中即通过）：降级 4 条（关联键零行 4）。
- 在册边界：`two_workflow_run` 在产线无写入方（DEC-R1-16），故 RUN 轨缺数属预期；TOOL 轨需两份 JSONL 同 traceId 成行，本臂未驱动真实工具调用即落缺数原因。

<!-- R1-RUNTIME-END -->
