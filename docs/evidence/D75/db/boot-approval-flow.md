# D75 E2E 族｜人工审批与暂停恢复真库端到端证据

- 批次 ID：`UNKNOWN（未注入 D75_BATCH_ID）`
- 门控：`D75_BOOT_RUN=null`（本件仅在门为 true 时生成）
- 生成方式：`ApprovalFlowBootTest`（门控 `D75_BOOT_RUN=true`）
- 环境：OS Windows／JDK 21.0.7／MySQL 9.7.0（本机 127.0.0.1:3306，库 ai_db）
- 夹具租户：`two-fixture-d75-e2e`；审批台账：`docs/temp_docs/D75/boot/approval-ledger.jsonl`
- 覆盖表：`two_ticket_draft`／`two_ticket_approval`／`two_workflow_state`（本代零建表零 ALTER，DEC-07 甲）
- 是否 Mock／是否真主链：三载体（库行／台账／日志）为<b>真库真写</b>；续链口为<b>计数桩</b>，真主链证据在 R2 族 E2E-12（本件不声称真主链）

## 过程留痕

- 回收他表遗留行（前后两次之一，开跑前） = [two_mainline_step=0, two_workflow_run=0]（口径：tenant_id = 'two-fixture-d75-e2e'）
- 前态全部 two_ 表行数基线 = {two_approval_resume_task=0, two_auth_principal=0, two_mainline_step=0, two_route_decision=0, two_spare_part_stock=0, two_ticket_approval=0, two_ticket_draft=0, two_vector_chunk_index=8, two_vector_index_task=3, two_workflow_recovery=0, two_workflow_run=0, two_workflow_state=0}
- E2E-02 驳回：AP-OUT|event=REJECT_CLOSED|released=true|to=CANCELLED|writes=2|resume=false|replay=false|terminal=REJECT_CLOSED|task=-|taskStatus=-|try=0|reason=AP_FLOW_REJECTED_REASON_KEPT|dispatch=AP_FLOW_RESUME_NOT_REQUIRED；comment 列长度=24，状态轴 error_summary 长度=0
- E2E-06 写前即拒（终态挂起行）：AP-OUT|event=RESUME_FAILED|released=false|to=-|writes=0|resume=false|replay=false|terminal=RESUME_FAILED|task=-|taskStatus=-|try=0|reason=AP_FLOW_STATE_NOT_PAUSED|dispatch=-；审批行增=0（R1→R2 翻转项）
- E2E-04 越权：guard 拒后库面零增；补做批准后关联行 run=WFS-70e4807c519228cb6002377d8d1d6dc6
- E2E-05 过期：AP-OUT|event=WINDOW_LAPSED|released=false|to=-|writes=0|resume=false|replay=false|terminal=WINDOW_LAPSED|task=-|taskStatus=-|try=0|reason=AP_FLOW_WINDOW_LAPSED|dispatch=-；视图态=EXPIRED
- E2E-03 重复：AP-OUT|event=DUPLICATE_REPLAYED|released=false|to=-|writes=0|resume=false|replay=false|terminal=DUPLICATE_REPLAYED|task=-|taskStatus=-|try=0|reason=AP_FLOW_IDEMPOTENT_REPLAY|dispatch=-；关联行版本保持 2
- E2E-01 批准：AP-OUT|event=APPROVE_RELEASED|released=true|to=SUCCEEDED|writes=2|resume=true|replay=false|terminal=RESUME_SUCCEEDED|task=-|taskStatus=-|try=0|reason=AP_FLOW_APPROVED|dispatch=AP_FLOW_TASK_NOT_PERSISTED；关联行 run=WFS-4223e2d5b04a8681bdac58ce567ca42e draft=DR-b0930ff0e78e9b1c328c8279018b629c

## 收尾与清理

- 本代写过的草稿 = [DR-9aab1dbcaa70f75e7958b2be8f7ca99e, DR-008ffe93903829ee52b32d9096a7e6fa, DR-616a0e3c8547127d73893d61dcb87ed8, DR-c425825a28d2ee8a1defeec016a45bdd, DR-d78ec524cf7d642981f22c975e580eb6, DR-b0930ff0e78e9b1c328c8279018b629c]
- 本代写过的状态行 run = [WFS-000000000000000000000000ab5d4c11, WFS-000000000000000000000000ab5d4c12, WFS-000000000000000000000000ab5d4c13, WFS-000000000000000000000000ab5d4c14, WFS-000000000000000000000000ab5d4c15, WFS-000000000000000000000000ab5d4c16]
- 夹具清理 DELETE 影响行数：approval=5，draft=6，state=10（口径：tenant_id = 'two-fixture-d75-e2e'）
- 清理后本夹具租户三表行数 = 0/0/0
- 其余 two_ 表行数漂移集 = []（必须空集；非空即本族串了别家的表）
- 审批台账文件 = E:\AI\project\AI-Learning-two-lp\M7_Java_ds\D75\D75_PLE_AOACL\docs\temp_docs\D75\boot\approval-ledger.jsonl，末态行数 = 5
- 本代零建表零 ALTER：未执行任何 DDL，仅复用 D65／D67 在册行（DEC-07 甲）

## 覆盖边界（避免被读成「全链路已验」）

- 已验：草稿建键落库、挂起状态行、人工裁决与双载体审计、关联状态行的 draft_id 填充与收口、幂等重放、过期视图、恢复失败留真。
- 未验（刻意）：批准后的续链主链真跑——boot 臂续链口为计数桩，真主链由 D66 的 boot 臂在册覆盖；本代只证「批准臂恰好调用一次、其余四臂 0 次」。
- 未验（环境）：`AccessGuard` 的文档级范围校验与本主题无交叠，只在 E2E-04 作为角色权威出现。
