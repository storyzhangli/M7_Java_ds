# D77 幂等回归报告｜八枚键轴 × 五类故障（现算件）

- 本代模块：`D77_AW_RAIR`（主题：可恢复性与幂等回归；骨架来源：D71 迁移，零 DDL、零 MQ）
- 批次：`UNKNOWN`　生成件：`RegressDeliverablesTest#generateIdempotencyReport`
- 数字口径：以下全部数字由本件运行时现算（`RegressRound`／`RecoverableNodeCatalog`／`IdempotencyKeyLedger`），零手抄、零历史快照
- 判定四态：`HELD` 已验成立／`DRIFT` 回归漂移／`NOT_RUN` 未执行／`UNKNOWN` 依据缺失——后两态一律不计通过

## 1. 结论

- 在册键轴 8 枚，前缀互斥且互不为前缀（IK-5 现算），逐枚形态串现读在册常量或按在册常量派生（零复刻）
- 可逐字复现的稳定轴 5 枚、随机号段轴 3 枚；随机轴两次取值必不同值且仍合形态（IK-4）
- 同输入两次构造同值：五枚稳定轴全部命中（IK-3 逐枚 `matches` 现算）
- 库面兜底 7 枚 uk 名在 DDL 现扫集中（RS-4a 逐字对账）；真库冲突行为 NOT RUN（无库面证据件；库面事实暂以 DDL 现扫为据）

## 2. 键轴册

| 轴 | 前缀 | 形态 | 来源 | 构造点 | 确定性 | 库面兜底 | 列宽 | 关联节点 | 重放语义 |
|---|---|---|---|---|---|---|---|---|---|
| `WS-` | 状态事件键 | `WorkflowStateEventPolicy#keyOf` | DETERMINISTIC | WS-a7fa5cf891c88d30f10049be4497a81e | `uk_two_workflow_state_run` | 4 枚节点 |
| `WFS-` | 运行标识 | `MainlineRequest#newRunId` | NONCE_RANDOM | （随机号段，逐字不stable） | `uk_two_workflow_run_id` | 8 枚节点 |
| `DR-` | 工单草稿键 | `TicketDraftIdempotencyPolicy#keyOf` | DETERMINISTIC | DR-0c9e53b99cece2f8d2c781029c8d7979 | `uk_two_ticket_draft_key` | 1 枚节点 |
| `AP-` | 审批幂等键 | `TicketApprovalIdempotencyPolicy#keyOf` | DETERMINISTIC | AP-7c92cf241b0a87780e26798e00005a19 | `uk_two_ticket_approval_key` | 1 枚节点 |
| `ART-` | 恢复任务键 | `ResumeTaskPolicy#taskKeyOf` | DETERMINISTIC | ART-38f331a353e84558351c152dbefd1c2a | `uk_two_approval_resume_task_key` | 1 枚节点 |
| `WFC-` | 链尝试键 | `LoopGuard#newChainId` | NONCE_RANDOM | （随机号段，逐字不stable） | `uk_two_workflow_recovery_attempt` | 3 枚节点 |
| `RTD-` | 路由判定键 | `RouteDecisionJournal#newDecisionId` | NONCE_RANDOM | （随机号段，逐字不stable） | `uk_two_route_decision_id` | 2 枚节点 |
| `CAND-` | 候选引用位 | `SessionDerivedTicketAdapter#refOf` | DETERMINISTIC | CAND-5ec794855c2b | `无库面落点` | 1 枚节点 |

## 3. 稳定样本键（由在册构造函数本身算出）

| 轴 | 样本键 | 合形态 | 两次同值 |
|---|---|---|---|
| `STATE_EVENT` | `WS-a7fa5cf891c88d30f10049be4497a81e` | 是 | 是 |
| `TICKET_DRAFT` | `DR-0c9e53b99cece2f8d2c781029c8d7979` | 是 | 是 |
| `TICKET_APPROVAL` | `AP-7c92cf241b0a87780e26798e00005a19` | 是 | 是 |
| `RESUME_TASK` | `ART-38f331a353e84558351c152dbefd1c2a` | 是 | 是 |
| `CANDIDATE_REF` | `CAND-5ec794855c2b` | 是 | 是 |

## 4. 随机号段轴（不可逐字复现，判据只在形态与不碰撞）

| 轴 | 第一次 | 第二次 | 不同值 | 合形态 |
|---|---|---|---|---|
| `RUN` | `WFS-4d130ccf68474f0a8fcb5eae61ad02f8` | `WFS-88d12f9cd2934592b541652520e14e1f` | 是 | 是 |
| `CHAIN_ATTEMPT` | `WFC-6ce34408d2e7424686bf16ac636072c7` | `WFC-dd52c86380c54368bcf9a40a872e1719` | 是 | 是 |
| `ROUTE_DECISION` | `RTD-08361ffa5f6a473e8352523f8917daae` | `RTD-0a6d694e9ead44858ea3e5a5221943b4` | 是 | 是 |

## 5. 五类故障的幂等判据回放

| 用例 | 故障轴 | 判定 | 已执行／总数 | 期望探针 | 首条实值 |
|---|---|---|---|---|---|
| R01 | PROCESS_RESTART | HELD | 3/3 | NA(自标记号) | `AUTHZ|1|SAFE|0|0|com.zl.d77.workflow.failure.RecoveryPolicy#standard|-;CLASSIFY|2|SAFE|0|0|com.zl.d77.workflow.failure.RecoveryPolicy#standard|-;CONTEXT_LOAD|3|UNSAFE|0|0|com.zl.d77.workflow.execution.ExecutionRecoveryService#recoverStale|uk_session_sequence;RETRIEVE|4|SAFE|0|3|com.zl.d77.workflow.failure.RecoveryPolicy#decide|-;RISK_GATE|5|SAFE|0|0|com.zl.d77.workflow.failure.RecoveryPolicy#standard|-;EMIT|6|SAFE|1|2|com.zl.d77.workflow.failure.WorkflowRecoveryController#execute|uk_two_ticket_draft_key;APPROVAL|7|SAFE|3|1|com.zl.d77.workflow.resume.ApprovalResumeOutbox#submit|uk_two_ticket_approval_key;AUDIT|8|UNSAFE|0|0|com.zl.d77.workflow.resume.ResumeDispatcher#dispatch|uk_two_workflow_run_id` |
| R02 | PROCESS_RESTART | HELD | 3/3 | HIT | `RETRY_REDRIVE|REDRIVE_ALLOWED|RUNNING` |
| R03 | PROCESS_RESTART | HELD | 3/3 | NA(自标记号) | `1:TOOL_TIMEOUT:RETRY_REDRIVE:RUNNING/2:TOOL_UPSTREAM_ERROR:TERMINATE:FAILED/` |
| R04 | PROCESS_RESTART | HELD | 4/4 | NA(自标记号) | `2026-12-25T12:02` |
| R05 | PROCESS_RESTART | HELD | 3/3 | NA(自标记号) | `NONE` |
| R06 | PROCESS_RESTART | HELD | 3/3 | HIT | `NO_FAILURE` |
| R07 | DUPLICATE_EVENT | HELD | 3/3 | NA(自标记号) | `WS-a7fa5cf891c88d30f10049be4497a81e` |
| R08 | DUPLICATE_EVENT | HELD | 3/3 | NA(自标记号) | `distinct` |
| R09 | DUPLICATE_EVENT | HELD | 4/4 | NA(自标记号) | `DR-0c9e53b99cece2f8d2c781029c8d7979` |
| R10 | DUPLICATE_EVENT | HELD | 3/3 | NA(自标记号) | `1+0` |
| R11 | DUPLICATE_EVENT | HELD | 3/3 | HIT | `WF_ATTEMPT_REJECT_GAP: chain=WFC-bf8ff7af1080a51fb98bd6cec48797a9 期望尝试号 2，实=6（尝试号必须连续，跳号＝伪造进度）` |
| R12 | DUPLICATE_EVENT | HELD | 4/4 | HIT | `uk_two_workflow_state_run∈轴册=true` |
| R13 | DATABASE_TIMEOUT | HELD | 3/3 | HIT | `RUNTIME_FAILURE` |
| R14 | DATABASE_TIMEOUT | HELD | 4/4 | HIT | `RETRY` |
| R15 | DATABASE_TIMEOUT | HELD | 5/5 | HIT | `TERMINATE` |
| R16 | DATABASE_TIMEOUT | HELD | 4/4 | HIT | `WF_LOOP_GUARD_TRIP: chainId 轴尝试号 3 超过允许 run 数 2（首跑 1＋重驱 1）——重驱预算已尽，必须终止而非继续循环` |
| R17 | DATABASE_TIMEOUT | HELD | 4/4 | NA(自标记号) | `3` |
| R18 | APPROVAL_WRITEBACK | HELD | 4/4 | NA(自标记号) | `ART-38f331a353e84558351c152dbefd1c2a` |
| R19 | APPROVAL_WRITEBACK | HELD | 5/5 | NA(自标记号) | `2` |
| R20 | APPROVAL_WRITEBACK | HELD | 5/5 | NA(自标记号) | `true` |
| R21 | APPROVAL_WRITEBACK | HELD | 4/4 | HIT | `STATE_CONFLICT` |
| R22 | TOOL_DUPLICATE_RESPONSE | HELD | 4/4 | NA(自标记号) | `AP-7c92cf241b0a87780e26798e00005a19` |
| R23 | TOOL_DUPLICATE_RESPONSE | HELD | 3/3 | NA(自标记号) | `distinct` |
| R24 | TOOL_DUPLICATE_RESPONSE | HELD | 4/4 | NA(自标记号) | `[DUPLICATE]` |

## 6. 与库面对齐的兜底清单（现扫 DDL）

- DDL 现扫去重 uk 枚数=22
- 轴册登记 7 枚，全部命中现扫集：true
- 目录登记 4 枚，全部命中现扫集：true
- 两集同名 3 枚（会话轮次序 `uk_session_sequence` 属重复落库兜底而非幂等键轴，故只在目录出现——这是刻意差异，不是漏登记）

## 7. 未验证项

- NOT RUN（无库面证据件；库面事实暂以 DDL 现扫为据）
- 跨进程（真 JVM 重启）幂等：真重启臂仍为 NOT RUN（需容器重建门禁位）；已跑的是 RB-2 的「第二个账册实例重读同链」等价替代，同库同表不同装配——据此不得外推为「真重启已验」
