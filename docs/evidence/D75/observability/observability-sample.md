# 可观测样例（D75_AW_WSAO 当日交付物①）

- 本代模块：`D75_AW_WSAO`（主题：工作流安全与可观测性；骨架来源：D72 迁移，零 DDL、零 MQ）
- 批次：`D75-F4-final`　生成件：`ObservDeliverablesTest#renderSampleFile`
- 数据源：内存确定性夹具（`ObservFixtures`，TraceId 由 sha256 派生）＋五臂决策矩阵；真库臂留痕另见 `docs/evidence/D75/db/boot-observ-trace.md`
- 数字口径：以下全部枚数、耗时、跳数由本件运行时现算，零手抄、零历史快照

## 一、实例索引

| TraceId | 轨覆盖 | 记录数 | 步骤轨耗时合计 | 运行台账终态 | 关联一致性 |
| --- | --- | --- | --- | --- | --- |
| `fed96e0f59941f013aac19b3c538b120` | 7／9 | 13 | 1776 ms | ANSWERED | HELD |
| `8b8953d05682d2cdefa8dec95b4b8271` | 9／9 | 16 | 5718 ms | ANSWERED | HELD |
| `b251e89adf4631308727279b7e29863f` | 7／9 | 9 | 1063 ms | ANSWERED | HELD |
| `5edce5be1a8f4fadf67ef3497e452d8f` | 5／9 | 7 | 838 ms | CLARIFY_REQUIRED | HELD |
| `6a89df1c226695aedb94f4ccbeac0174` | 5／9 | 6 | 19 ms | ANSWERED | HELD |
| `250376befec2b5042e5a053fa3fb6341` | 5／9 | 7 | 1031 ms | GENERATION_FAILED | HELD |
| `3006afde61e3c657d2017f285636be5d` | 5／9 | 7 | 825 ms | REJECTED | HELD |

- 账汇总：`记录 65 条／TraceId 桶 7 个（含二跳未解析桶）／发现 1 条（阻断 0、告警 0、事实 1）／来源 真实 0、桩 0、夹具 65；一致性=HELD`
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`

## 二、逐实例全轨明细

### 样例 1｜TraceId `fed96e0f59941f013aac19b3c538b120`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `fed96e0f59941f013aac19b3c538b120` | `WFR-dac74f5113acc6825bb8cd77fb86cbe6` | AUTHZ>AUDIT | 596 ms | 无序数轴 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `fed96e0f59941f013aac19b3c538b120` | `WFR-dac74f5113acc6825bb8cd77fb86cbe6` | AUTHZ/GOVERNANCE | 5 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 主链步骤 | `fed96e0f59941f013aac19b3c538b120` | `WFR-dac74f5113acc6825bb8cd77fb86cbe6` | CLASSIFY/INTENT_CLASSIFY | 8 ms | 2 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 主链步骤 | `fed96e0f59941f013aac19b3c538b120` | `WFR-dac74f5113acc6825bb8cd77fb86cbe6` | CONTEXT_LOAD/EVIDENCE_RETRIEVAL | 120 ms | 3 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 主链步骤 | `fed96e0f59941f013aac19b3c538b120` | `WFR-dac74f5113acc6825bb8cd77fb86cbe6` | RETRIEVE/EVIDENCE_RETRIEVAL | 90 ms | 4 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 主链步骤 | `fed96e0f59941f013aac19b3c538b120` | `WFR-dac74f5113acc6825bb8cd77fb86cbe6` | RISK_GATE/GOVERNANCE | 10 ms | 5 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 主链步骤 | `fed96e0f59941f013aac19b3c538b120` | `WFR-dac74f5113acc6825bb8cd77fb86cbe6` | EMIT/ANSWER_GENERATION | 260 ms | 6 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 主链步骤 | `fed96e0f59941f013aac19b3c538b120` | `WFR-dac74f5113acc6825bb8cd77fb86cbe6` | AUDIT/GOVERNANCE | 3 ms | 7 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 状态机 | `fed96e0f59941f013aac19b3c538b120` | `WFR-dac74f5113acc6825bb8cd77fb86cbe6` | AUDIT | 596 ms | 7 | SUCCEEDED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | obs-u1 | 测试夹具 |
| 工具台账 | `fed96e0f59941f013aac19b3c538b120` | `WFR-dac74f5113acc6825bb8cd77fb86cbe6` | search_fault_manual | 88 ms | 2 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 路由决策 | `fed96e0f59941f013aac19b3c538b120` | — | RAG_WITH_APPROVAL | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 审批单 | `fed96e0f59941f013aac19b3c538b120` | — | TKT-fed96e0f | 无耗时轴 | 无序数轴 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 工单草稿 | `（经 draft_id 二跳）` | `WFR-dac74f5113acc6825bb8cd77fb86cbe6` | DR-0d315002f234f8075458b97e46b6d33d | 无耗时轴 | 无序数轴 | EMITTED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）＋审批单（直轴）＋工单草稿（二跳轴）；未覆盖：续跑任务／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 2｜TraceId `8b8953d05682d2cdefa8dec95b4b8271`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `8b8953d05682d2cdefa8dec95b4b8271` | `WFR-cee6ae32d3d1e369cf6a9d7b47880d18` | AUTHZ>AUDIT | 1840 ms | 无序数轴 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `8b8953d05682d2cdefa8dec95b4b8271` | `WFR-cee6ae32d3d1e369cf6a9d7b47880d18` | AUTHZ/GOVERNANCE | 6 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 主链步骤 | `8b8953d05682d2cdefa8dec95b4b8271` | `WFR-cee6ae32d3d1e369cf6a9d7b47880d18` | CLASSIFY/INTENT_CLASSIFY | 9 ms | 2 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 主链步骤 | `8b8953d05682d2cdefa8dec95b4b8271` | `WFR-cee6ae32d3d1e369cf6a9d7b47880d18` | CONTEXT_LOAD/EVIDENCE_RETRIEVAL | 131 ms | 3 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 主链步骤 | `8b8953d05682d2cdefa8dec95b4b8271` | `WFR-cee6ae32d3d1e369cf6a9d7b47880d18` | RETRIEVE/EVIDENCE_RETRIEVAL | 96 ms | 4 | TOOL_EMPTY | `NO_EVIDENCE` | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 主链步骤 | `8b8953d05682d2cdefa8dec95b4b8271` | `WFR-cee6ae32d3d1e369cf6a9d7b47880d18` | RISK_GATE/GOVERNANCE | 11 ms | 5 | PENDING_APPROVAL | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 主链步骤 | `8b8953d05682d2cdefa8dec95b4b8271` | `WFR-cee6ae32d3d1e369cf6a9d7b47880d18` | APPROVAL/GOVERNANCE | 0 ms | 6 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 主链步骤 | `8b8953d05682d2cdefa8dec95b4b8271` | `WFR-cee6ae32d3d1e369cf6a9d7b47880d18` | EMIT/ANSWER_GENERATION | 640 ms | 7 | GENERATION_FAILED | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 主链步骤 | `8b8953d05682d2cdefa8dec95b4b8271` | `WFR-cee6ae32d3d1e369cf6a9d7b47880d18` | AUDIT/GOVERNANCE | 4 ms | 8 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 状态机 | `8b8953d05682d2cdefa8dec95b4b8271` | `WFR-cee6ae32d3d1e369cf6a9d7b47880d18` | AUDIT | 1840 ms | 8 | SUCCEEDED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | obs-u1 | 测试夹具 |
| 工具台账 | `8b8953d05682d2cdefa8dec95b4b8271` | `WFR-cee6ae32d3d1e369cf6a9d7b47880d18` | create_ticket_draft | 41 ms | 1 | TOOL_EMPTY | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 路由决策 | `8b8953d05682d2cdefa8dec95b4b8271` | — | TOOL_WITH_APPROVAL | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 审批单 | `8b8953d05682d2cdefa8dec95b4b8271` | — | TKT-8b8953d0 | 无耗时轴 | 无序数轴 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 续跑任务 | `8b8953d05682d2cdefa8dec95b4b8271` | `WFR-cee6ae32d3d1e369cf6a9d7b47880d18` | RST-8b8953d0/1 | 1100 ms | 1 | DONE | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 恢复尝试 | `8b8953d05682d2cdefa8dec95b4b8271` | `WFR-cee6ae32d3d1e369cf6a9d7b47880d18` | source_code=redrive ＋ failed_node=EMIT | 无耗时轴 | 1 | RETRY | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 工单草稿 | `（经 draft_id 二跳）` | `WFR-cee6ae32d3d1e369cf6a9d7b47880d18` | DR-8b8953d0 | 无耗时轴 | 无序数轴 | EMITTED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）＋审批单（直轴）＋续跑任务（直轴）＋工单草稿（二跳轴）＋恢复尝试（二跳轴）（全覆盖 9／9）
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 3｜TraceId `b251e89adf4631308727279b7e29863f`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `b251e89adf4631308727279b7e29863f` | `WFR-b8bd4bdc6d504620bab8930a35c8cd36` | AUTHZ>EMIT | 325 ms | 无序数轴 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `b251e89adf4631308727279b7e29863f` | `WFR-b8bd4bdc6d504620bab8930a35c8cd36` | AUTHZ/GOVERNANCE | 5 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 主链步骤 | `b251e89adf4631308727279b7e29863f` | `WFR-b8bd4bdc6d504620bab8930a35c8cd36` | RETRIEVE/EVIDENCE_RETRIEVAL | 80 ms | 2 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 主链步骤 | `b251e89adf4631308727279b7e29863f` | `WFR-b8bd4bdc6d504620bab8930a35c8cd36` | EMIT/ANSWER_GENERATION | 240 ms | 3 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 状态机 | `b251e89adf4631308727279b7e29863f` | `WFR-b8bd4bdc6d504620bab8930a35c8cd36` | AUDIT | 325 ms | 3 | SUCCEEDED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | obs-u1 | 测试夹具 |
| 工具台账 | `b251e89adf4631308727279b7e29863f` | `WFR-b8bd4bdc6d504620bab8930a35c8cd36` | search_fault_manual | 88 ms | 1 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 路由决策 | `b251e89adf4631308727279b7e29863f` | — | RAG_DIRECT | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 审批单 | `b251e89adf4631308727279b7e29863f` | — | TKT-b251e89a | 无耗时轴 | 无序数轴 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 工单草稿 | `（经 draft_id 二跳）` | `WFR-b8bd4bdc6d504620bab8930a35c8cd36` | DR-b251e89a | 无耗时轴 | 无序数轴 | EMITTED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）＋审批单（直轴）＋工单草稿（二跳轴）；未覆盖：续跑任务／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 4｜TraceId `5edce5be1a8f4fadf67ef3497e452d8f`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `5edce5be1a8f4fadf67ef3497e452d8f` | `WFR-c3781defefe571b092d03dafb3db35b9` | AUTHZ>EMIT | 256 ms | 无序数轴 | CLARIFY_REQUIRED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `5edce5be1a8f4fadf67ef3497e452d8f` | `WFR-c3781defefe571b092d03dafb3db35b9` | AUTHZ/GOVERNANCE | 6 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 主链步骤 | `5edce5be1a8f4fadf67ef3497e452d8f` | `WFR-c3781defefe571b092d03dafb3db35b9` | RETRIEVE/EVIDENCE_RETRIEVAL | 70 ms | 2 | TOOL_EMPTY | `NO_EVIDENCE` | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 主链步骤 | `5edce5be1a8f4fadf67ef3497e452d8f` | `WFR-c3781defefe571b092d03dafb3db35b9` | EMIT/ANSWER_GENERATION | 180 ms | 3 | CLARIFY_REQUIRED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 状态机 | `5edce5be1a8f4fadf67ef3497e452d8f` | `WFR-c3781defefe571b092d03dafb3db35b9` | AUDIT | 256 ms | 3 | SUCCEEDED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | obs-u1 | 测试夹具 |
| 工具台账 | `5edce5be1a8f4fadf67ef3497e452d8f` | `WFR-c3781defefe571b092d03dafb3db35b9` | search_fault_manual | 70 ms | 1 | TOOL_EMPTY | `NO_EVIDENCE` | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 路由决策 | `5edce5be1a8f4fadf67ef3497e452d8f` | — | CLARIFY | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）；未覆盖：审批单／续跑任务／工单草稿／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 5｜TraceId `6a89df1c226695aedb94f4ccbeac0174`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `6a89df1c226695aedb94f4ccbeac0174` | `WFR-793fd32e3b86ccdf51d1005af4d374ea` | AUTHZ>AUDIT | 6 ms | 无序数轴 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `6a89df1c226695aedb94f4ccbeac0174` | `WFR-793fd32e3b86ccdf51d1005af4d374ea` | AUTHZ/GOVERNANCE | 4 ms | 1 | DENIED | `TOOL_DENIED_SCOPE` | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 主链步骤 | `6a89df1c226695aedb94f4ccbeac0174` | `WFR-793fd32e3b86ccdf51d1005af4d374ea` | AUDIT/GOVERNANCE | 2 ms | 2 | ANSWERED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 状态机 | `6a89df1c226695aedb94f4ccbeac0174` | `WFR-793fd32e3b86ccdf51d1005af4d374ea` | AUDIT | 6 ms | 2 | FAILED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | obs-u1 | 测试夹具 |
| 工具台账 | `6a89df1c226695aedb94f4ccbeac0174` | `WFR-793fd32e3b86ccdf51d1005af4d374ea` | query_device_status | 1 ms | 1 | DENIED | `TOOL_DENIED_SCOPE` | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 路由决策 | `6a89df1c226695aedb94f4ccbeac0174` | — | DENY | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）；未覆盖：审批单／续跑任务／工单草稿／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 6｜TraceId `250376befec2b5042e5a053fa3fb6341`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `250376befec2b5042e5a053fa3fb6341` | `WFR-9913b107aa20ea5c3f2250d49da91887` | AUTHZ>EMIT | 312 ms | 无序数轴 | GENERATION_FAILED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `250376befec2b5042e5a053fa3fb6341` | `WFR-9913b107aa20ea5c3f2250d49da91887` | AUTHZ/GOVERNANCE | 7 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 主链步骤 | `250376befec2b5042e5a053fa3fb6341` | `WFR-9913b107aa20ea5c3f2250d49da91887` | RETRIEVE/EVIDENCE_RETRIEVAL | 95 ms | 2 | TOOL_EMPTY | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 主链步骤 | `250376befec2b5042e5a053fa3fb6341` | `WFR-9913b107aa20ea5c3f2250d49da91887` | EMIT/ANSWER_GENERATION | 210 ms | 3 | GENERATION_FAILED | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 状态机 | `250376befec2b5042e5a053fa3fb6341` | `WFR-9913b107aa20ea5c3f2250d49da91887` | AUDIT | 312 ms | 3 | FAILED | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d75-obs | obs-u1 | 测试夹具 |
| 工具台账 | `250376befec2b5042e5a053fa3fb6341` | `WFR-9913b107aa20ea5c3f2250d49da91887` | search_fault_manual | 95 ms | 2 | TOOL_ERROR | `TOOL_UPSTREAM_ERROR` | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 路由决策 | `250376befec2b5042e5a053fa3fb6341` | — | RAG_WITH_APPROVAL | 无耗时轴 | 无序数轴 | ALLOW | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋工具台账（直轴）＋路由决策（直轴）；未覆盖：审批单／续跑任务／工单草稿／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

### 样例 7｜TraceId `3006afde61e3c657d2017f285636be5d`

| 轨 | TraceId | run | 步骤名称 | 耗时 | 序号 | 状态 | 失败码 | 身份来源 | 脱敏 | 租户 | 用户 | 来源 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 运行台账 | `3006afde61e3c657d2017f285636be5d` | `WFR-04799af04bcd88b93bbde38f09fa84ae` | AUTHZ>EMIT | 275 ms | 无序数轴 | REJECTED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | obs-u1 | 测试夹具 |
| 主链步骤 | `3006afde61e3c657d2017f285636be5d` | `WFR-04799af04bcd88b93bbde38f09fa84ae` | AUTHZ/GOVERNANCE | 5 ms | 1 | APPROVED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 主链步骤 | `3006afde61e3c657d2017f285636be5d` | `WFR-04799af04bcd88b93bbde38f09fa84ae` | CONTEXT_LOAD/EVIDENCE_RETRIEVAL | 120 ms | 2 | TOOL_OK | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 主链步骤 | `3006afde61e3c657d2017f285636be5d` | `WFR-04799af04bcd88b93bbde38f09fa84ae` | EMIT/ANSWER_GENERATION | 150 ms | 3 | REJECTED | `APPROVAL_TICKET_EXPIRED` | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 状态机 | `3006afde61e3c657d2017f285636be5d` | `WFR-04799af04bcd88b93bbde38f09fa84ae` | AUDIT | 275 ms | 3 | EXPIRED | `APPROVAL_TICKET_EXPIRED` | 服务端可信 | 已脱敏 | two-fixture-d75-obs | obs-u1 | 测试夹具 |
| 审批单 | `3006afde61e3c657d2017f285636be5d` | — | TKT-3006afde | 无耗时轴 | 无序数轴 | REJECTED | `APPROVAL_TICKET_EXPIRED` | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |
| 工单草稿 | `（经 draft_id 二跳）` | `WFR-04799af04bcd88b93bbde38f09fa84ae` | DR-3006afde | 无耗时轴 | 无序数轴 | EMITTED | — | 服务端可信 | 已脱敏 | two-fixture-d75-obs | — | 测试夹具 |

- 轨覆盖：运行台账（直轴）＋主链步骤（直轴）＋状态机（直轴）＋审批单（直轴）＋工单草稿（二跳轴）；未覆盖：工具台账／路由决策／续跑任务／恢复尝试
- 判定行：`CROSS_TRACK_OWNER=OK；RUN_BINDING=OK；BRIDGE_RESOLUTION=OK；STEP_SEQUENCE=OK；ROUND_CAP=OK；DURATION_AXIS=INFO(1)；IDENTITY_TRUST=OK；MASKING=OK；TRACE_COVERAGE=OK；TRACE_FORM=OK(hex=61,prefix=0,loose=0)；SOURCE_SEPARATION=OK`
- 阻断级发现：无（该实例跨轨关联与审计面 HELD）

## 三、轨册（可观测落点的唯一权威）

| 轨 | 库面落点 | 关联轴 | 桥接键 | 耗时轴来源 | 序号轴来源 | 自带 user_id |
| --- | --- | --- | --- | --- | --- | --- |
| RUN（运行台账） | `two_workflow_run` | DIRECT | — | started_at→finished_at | 无序数轴 | 是 |
| STEP（主链步骤） | `two_mainline_step` | DIRECT | — | started_at→finished_at | step_seq | 否 |
| STATE（状态机） | `two_workflow_state` | DIRECT | — | started_at→updated_at（跨度） | step_seq | 是 |
| TOOL（工具台账） | `docs/temp_docs/D75/tool-ledger.jsonl（ToolCallLedgerEntry 21 列，权威源）＋tool-exec-record.jsonl（ToolExecutionRecord 15 分量，仅补 attempt_count）` | DIRECT | — | elapsedMillis（tool-ledger.jsonl 的 ToolCallLedgerEntry.elapsedMillis，R1 改权威源） | attemptCount（补充源 tool-exec-record.jsonl，权威源 21 列无重试计数） | 否 |
| ROUTE（路由决策） | `two_route_decision` | DIRECT | — | 无耗时轴 | 无序数轴 | 否 |
| APPROVAL（审批单） | `two_ticket_approval` | DIRECT | — | 无耗时轴 | 无序数轴 | 否 |
| RESUME（续跑任务） | `two_approval_resume_task` | DIRECT | — | claimed_at→finished_at | attempt_no | 否 |
| DRAFT（工单草稿） | `two_ticket_draft` | BRIDGE | `draft_id` | 无耗时轴 | 无序数轴 | 否 |
| RECOVERY（恢复尝试） | `two_workflow_recovery` | BRIDGE | `run_id` | 无耗时轴 | attempt_no | 否 |

- 轨数：9（直轴 7／二跳 2）
- 步骤名取值口径与状态轴权威枚举逐轨登记于 `ObservTrack`，本件不复述常量值
