# D76-R2 会话租户轴 DDL 迁移与历史数据处置说明

- 批次：D76-R2-full-r2
- 目标库：本机 MySQL `9.7.0-commercial`／schema `ai_db`（连接串与口令取自主配置占位符，口令不落任何证据件）
- 执行器：`docs/temp_docs/D76/D76R2Migrate.java`（读脚本→剥 `--` 注释→按分号切分→UPDATE 段事务内执行后 ROLLBACK→合成行读写验证→PASS/FAIL 现算计数）
- 执行日志：`logs/D76/R2-db-migrate-5.log`（终态 PASS=19 FAIL=0）、`logs/D76/R2-db-post-boot.log`（boot 取证后复跑，PASS=19 FAIL=0）
- 失败留痕（构成"脚本曾不可执行→已修正"的证据链，禁删）：`logs/D76/R2-db-migrate-3.log`、`logs/D76/R2-db-migrate-4.log`

## 一、在册迁移件

| 件 | 行数 | 字节 | 性质 | 真实库执行状态 |
| --- | --- | --- | --- | --- |
| `db/migration/D76-R2-01-chat-session-tenant.sql` | 115 | 6655 | 加列＋建索引（可空叠加列，无破坏性动作） | **PASS**（执行 2 次，第 2 次验证幂等） |
| `db/migration/D76-R2-01-rollback.sql` | 45 | 2725 | 探测式回滚件（列/索引存在才删） | NOT RUN（迁移无副作用需回滚，保留待需） |
| `db/migration/D76-R2-02-chat-session-backfill.sql` | 148 | 8662 | 只读探测＋人工决策登记表建表＋回填 UPDATE 段 | 探测段与建表段 **PASS**；UPDATE 段事务内执行后 **ROLLBACK**（有意不落库） |
| `db/migration/D76-R2-03-dev-principal-template.sql` | 52 | 3234 | 合成凭据登记模板（零明文/零摘要值） | 脚本形制 NOT RUN；等价 INSERT 形制由 `AccessAssemblyR2BootTest#SR2-B03` 通过 JDBC 真实执行并按前缀清理归零 |

> 记法区分：**脚本件未跑** ≠ **该 SQL 形制未验证**。D76-R2-03 的插入语义（`SHA2(?,256)` 为键、`device_scopes` 以 `CAST(? AS JSON)` 入列、1 天过期）已由 SR2-B03 以等价 PreparedStatement 在真实库跑通并取证，但本代没有把该模板文件的字面语句直接灌库，避免在册库里留下非本轮清理条件的行。

## 二、迁移前后对账（真实库现查）

| 项 | 迁移前 | 迁移后（终态） | 判定 |
| --- | --- | --- | --- |
| `chat_session` 列数 | 11 | 13（＋`tenant_id`、＋`dept_id`） | PASS |
| `chat_message` 列数 | 12 | 14（＋`tenant_id`、＋`dept_id`） | PASS |
| 新列类型/可空 | — | `varchar(64)`／`IS_NULLABLE=YES`（双表四列） | PASS |
| `chat_session` 行数 | 2604 | 2604 | PASS（加列零改行） |
| `chat_message` 行数 | 5168 | 5168 | PASS |
| 索引 | 无租户轴 | `idx_owner_tenant_recent`（session）、`idx_session_tenant_sequence`（message） | PASS |
| 已归属行数 | 0 | `chat_session` 0／`chat_message` 0 | PASS（本轮不落任何归属结论） |
| 未归属行数 | 2604 | 2604 | PASS |
| 消息行与会话行租户不一致 | — | `mismatched_message_rows=0` | PASS |
| 孤儿消息（无对应会话） | — | `orphan_message_rows=0` | PASS |
| 人工决策登记表 | 不存在 | `chat_session_tenant_backfill_map` 已建，行数 0 | PASS |
| 合成验证残留 | — | `TEST-R2-` 前缀行 0（写入 2 行，清理 2 行） | PASS |

执行序（日志段落标题即执行序）：`0 连接与基线` → `1 执行 D76-R2-01` → `2 DDL 后核对` → `3 幂等复跑 D76-R2-01` → `4 D76-R2-02 探测段＋建表段，UPDATE 段事务内执行后 ROLLBACK` → `5 应用读写路径的真实链路验证（合成行）` → `6 对账`。

第 5 段用与 `ChatHistoryService`／两个 Mapper 逐字同形制的 SQL 验证三态：同租户读命中、跨租户读 0 行、**未归属行按任一可信租户读 0 行**（fail-closed 在 SQL 层成立），并验证 `lockSessionForUpdate(sessionId, tenantId)` 的 `AND tenant_id = ? FOR UPDATE` 可执行且命中。

## 三、历史数据为什么"不回填"（裁决依据）

回填只承认两类可信证据，缺一律保持 `NULL`：

1. **凭据表唯一映射**：`chat_session.owner_id → two_auth_principal.user_id` 且该 user 在本册只有一个租户（`candidate_tenants=1`）；
2. **人工决策登记表**：`chat_session_tenant_backfill_map(session_id, tenant_id, dept_id, decided_by, decided_at, reason)`——由人逐条签字后，脚本第 4 段 UPDATE 才承认。

真实库现查结论（日志原文摘要）：

| owner_id | 会话行数 | candidate_tenants | 处置 |
| --- | --- | --- | --- |
| `ut-default` | 2488 | 0 | UNMATCHED（默认不回填） |
| `userA` | 28 | 0 | UNMATCHED |
| `adminT1`／`userB`／`userC` | 24／24／24 | 0 | UNMATCHED |
| `dev-user` | 11 | 0 | **ANONYMOUS_POOL**（开发态匿名池，明确禁止赋租户） |
| `TEST-U-USER-A` | 4 | 0 | UNMATCHED |
| `TEST-U-USER-B` | 1 | 0 | UNMATCHED |

决定性事实：`two_auth_principal` 实测 **0 行**（在册凭据表为空），故 `MATCHABLE=0`、`AMBIGUOUS=0`——**历史 2604 行会话在本仓在册数据里没有任何可靠归属来源**。按用户硬约束「无法可靠确认归属的历史数据不得默认放行」，本代不猜归属，登记为 DEF-11（P1 OPEN）。

未归属的运行时后果（已实测，非推断）：任何租户身份读不到这些历史会话，接口返回与"会话不存在"同型文案（不泄露存在性）；`chat_message` 侧因消息行冗余 `tenant_id` 亦同步不可见。

## 四、脚本语法纠错记录（MySQL 9.x 实测）

| 现象 | 错误码 | 根因 | 修正 |
| --- | --- | --- | --- |
| `ALTER TABLE ... ADD COLUMN IF NOT EXISTS ...` | 1064 | `IF NOT EXISTS` 属 MariaDB 方言，MySQL 9.7 不支持 | 改为 `information_schema.COLUMNS` 探测 ＋ `SET @sql := IF(...)` ＋ `PREPARE/EXECUTE/DEALLOCATE`；索引同理走 `information_schema.STATISTICS` |
| `cm.tenant_id <=> NOT cs.tenant_id` | 1064 | MySQL 不允许裸 `NOT` 落在比较运算符右侧 | 改为 `(cm.tenant_id IS NULL) <> (cs.tenant_id IS NULL) OR ...` 的显式同缺/同有判断 |

两条已写进脚本头注释，作为"本代实测纠正"而非"经验推断"在册。

## 五、回滚与不可逆性

- 迁移件仅做**可空叠加列**与**新增索引**，不含 `DROP`／`TRUNCATE`／`DELETE`（由 `SD-03` 现扫断言锁定：迁移件出现 `DROP TABLE`／`truncate`／加列件出现 `delete from` 即判红）。
- 因此加列本身对既有数据零影响（行数逐字不变已实测），回滚件仅在需要撤回形态时使用。
- **不做** `NOT NULL` 收紧：收紧不可逆，且会把 2604 行历史数据永久封死在写入路径之外；该取舍写进 `DEF-02` 处置说明。
- `D76-R2-02` 的 UPDATE 段默认**不落库**（探测式执行后回滚），需要真正回填时必须先满足第一节的证据前置，并由用户逐项授权。

## 六、待授权后续动作

| 动作 | 需授权内容 | 推荐路径 |
| --- | --- | --- |
| 找回历史会话 | 逐条填写 `chat_session_tenant_backfill_map` 或授权按业务规则一次性归属 | 先登记表（可审计、可撤回），拒绝按 owner 名猜租户 |
| 清理匿名池 | `ut-default` 2488 行／`dev-user` 11 行的删除或归档 | 属不可逆数据清理，须单独授权并先备份；脚本件不提供 `DELETE` |
| 提示词模板租户化 | `prompt_template` 全链加租户列（DEF-12） | 先裁决"模板是否允许租户私有化"，再走加列＋26 行迁移 |
| 拒绝审计落库 | 建 `d76_admin_audit` 表（DEF-14） | 下代建表；本轮如实保留 NOT RUN |
