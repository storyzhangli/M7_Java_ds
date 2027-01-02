-- ============================================================================
-- D76-R2-02：chat_session / chat_message 历史数据归属回填（库 ai_db）
-- 前置：D76-R2-01 已执行（tenant_id / dept_id 列存在且全为 NULL）。
--
-- 纪律（与 DEF-02 验收口径一致，禁“默认放行”）：
--   1) 归属只能来自两类证据：(A) 凭据表 two_auth_principal 中 user_id → tenant_id 的
--      **唯一**映射；(B) 人工决策登记表 chat_session_tenant_backfill_map。
--   2) 同名 owner 命中多个租户（歧义）、owner 无任何映射、匿名共享值（如 dev-user）
--      一律**不回填**，保持 NULL＝未归属＝读取拒绝；脚本禁止用「最近一条」「默认租户」
--      等启发式猜测归属。
--   3) 每一段 UPDATE 前都有对应的只读探测查询，必须先跑探测、核对影响行数再执行。
--   4) 全流程在事务内分段执行，任一段异常即整段回滚（MySQL autocommit 关闭）。
-- ============================================================================

-- ---------------------------------------------------------------------------
-- 第 0 段（只读）现状探测——迁移决策的输入，必须先出数再动手
-- ---------------------------------------------------------------------------
-- 0.1 会话行按 owner 的分布，以及每个 owner 在凭据表可映射到的租户数（0/1/>1）
SELECT cs.owner_id,
       COUNT(*)                                   AS session_rows,
       (SELECT COUNT(DISTINCT p.tenant_id)
          FROM two_auth_principal p
         WHERE p.user_id = cs.owner_id)           AS candidate_tenants,
       CASE
           WHEN cs.owner_id IN ('dev-user', '')      THEN 'ANONYMOUS_POOL（默认不回填）'
           WHEN (SELECT COUNT(DISTINCT p.tenant_id)
                   FROM two_auth_principal p
                  WHERE p.user_id = cs.owner_id) = 0  THEN 'UNMATCHED（默认不回填）'
           WHEN (SELECT COUNT(DISTINCT p.tenant_id)
                   FROM two_auth_principal p
                  WHERE p.user_id = cs.owner_id) > 1  THEN 'AMBIGUOUS（禁止回填，需人工裁决）'
           ELSE 'AUTO（第 2 段可回填）'
       END                                        AS disposition
  FROM chat_session cs
 GROUP BY cs.owner_id
 ORDER BY session_rows DESC;

-- 0.2 消息行与会话行的归属一致性（孤儿消息：session_id 在会话表无对应行）
SELECT COUNT(*) AS orphan_message_rows
  FROM chat_message m
 WHERE NOT EXISTS (SELECT 1 FROM chat_session s WHERE s.session_id = m.session_id);

-- ---------------------------------------------------------------------------
-- 第 1 段：人工决策登记表（幂等建表；本表是回填的第二类唯一证据来源）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `chat_session_tenant_backfill_map` (
    `owner_id`    VARCHAR(64)  NOT NULL COMMENT '会话 owner 值（历史事实，非新鉴权主体）',
    `tenant_id`   VARCHAR(64)  NOT NULL COMMENT '人工确认的归属租户',
    `dept_id`     VARCHAR(64)  NULL     COMMENT '人工确认的归属部门，可空',
    `evidence`    VARCHAR(255) NOT NULL COMMENT '归属依据（工单号/负责人/导出文件名等可追溯描述）',
    `decided_by`  VARCHAR(64)  NOT NULL COMMENT '决策人',
    `decided_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '决策时间',
    PRIMARY KEY (`owner_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = 'D76-R2 历史会话归属人工决策登记表（回填唯一允许的人工入口）';

-- 登记示例（必须替换为真实决策证据后才允许执行）：
-- INSERT INTO chat_session_tenant_backfill_map (owner_id, tenant_id, dept_id, evidence, decided_by)
-- VALUES ('userA', 't-actual-a', 'd-actual-a', '示例：迁移评估纪要 MR-2026-12-29', 'zhangli');

-- ---------------------------------------------------------------------------
-- 第 2 段（证据 A）：凭据表唯一映射回填
-- 仅当该 owner 在 two_auth_principal 中恰好映射到 1 个租户时才执行；
-- 多租户同名 owner（AMBIGUOUS）与无映射 owner（UNMATCHED）由 HAVING/= 1 天然排除。
-- ---------------------------------------------------------------------------
-- START TRANSACTION;
UPDATE chat_session cs
   JOIN (SELECT p.user_id,
                MIN(p.tenant_id) AS tenant_id,
                MIN(p.dept_id)   AS dept_id
           FROM two_auth_principal p
          GROUP BY p.user_id
         HAVING COUNT(DISTINCT p.tenant_id) = 1
       ) m ON m.user_id = cs.owner_id
   SET cs.tenant_id = m.tenant_id,
       cs.dept_id   = COALESCE(cs.dept_id, m.dept_id)
 WHERE cs.tenant_id IS NULL;
-- 核对影响行数 = 第 0.1 段 disposition='AUTO' 的 session_rows 合计，不符即 ROLLBACK;
-- COMMIT;

-- ---------------------------------------------------------------------------
-- 第 3 段（证据 B）：人工登记表回填
-- ---------------------------------------------------------------------------
-- START TRANSACTION;
UPDATE chat_session cs
   JOIN chat_session_tenant_backfill_map b ON b.owner_id = cs.owner_id
   SET cs.tenant_id = b.tenant_id,
       cs.dept_id   = COALESCE(cs.dept_id, b.dept_id)
 WHERE cs.tenant_id IS NULL;
-- COMMIT;

-- ---------------------------------------------------------------------------
-- 第 4 段：消息表跟随所属会话回填（会话仍为 NULL 的行保持 NULL，绝不猜）
-- ---------------------------------------------------------------------------
-- START TRANSACTION;
UPDATE chat_message cm
   JOIN chat_session cs ON cs.session_id = cm.session_id
   SET cm.tenant_id = cs.tenant_id,
       cm.dept_id   = cs.dept_id
 WHERE cm.tenant_id IS NULL
   AND cs.tenant_id IS NOT NULL;
-- COMMIT;

-- ---------------------------------------------------------------------------
-- 第 5 段（只读）对账：回填后必须出这三组数并归档
-- ---------------------------------------------------------------------------
-- 5.1 归属覆盖率
SELECT 'chat_session' AS tbl, COUNT(*) AS total_rows,
       COUNT(tenant_id) AS attributed_rows,
       COUNT(*) - COUNT(tenant_id) AS unattributed_rows
  FROM chat_session
UNION ALL
SELECT 'chat_message', COUNT(*), COUNT(tenant_id), COUNT(*) - COUNT(tenant_id)
  FROM chat_message;

-- 5.2 未归属残留（＝迁移后读取必然被拒的历史行，需业务确认是清理还是登记）
SELECT owner_id, COUNT(*) AS unattributed_sessions, MIN(created_at) AS oldest, MAX(created_at) AS newest
  FROM chat_session
 WHERE tenant_id IS NULL
 GROUP BY owner_id
 ORDER BY unattributed_sessions DESC;

-- 5.3 会话/消息归属不一致（应为 0）
-- 口径：两侧「是否为 NULL」必须同态，且都非 NULL 时值必须相等。
-- 注意（实测）：MySQL 不允许把裸 `NOT` 写在比较运算符右侧（`a <=> NOT b` 报 1064），
-- 故此处用布尔列相减的等价写法，不用 <字面量> 也不用 <=> NOT 组合。
SELECT COUNT(*) AS mismatched_message_rows
  FROM chat_message cm
  JOIN chat_session cs ON cs.session_id = cm.session_id
 WHERE (cm.tenant_id IS NULL) <> (cs.tenant_id IS NULL)
    OR (cm.tenant_id IS NOT NULL AND cs.tenant_id IS NOT NULL AND cm.tenant_id <> cs.tenant_id);

-- ---------------------------------------------------------------------------
-- 第 6 段（可选二段脚本，当前**禁止**执行）：收紧为 NOT NULL
-- 仅当第 5.2 段结果为 0 行（全量归属已确认）后，才可放开下面两语句；
-- 否则等价于把「未知归属」强行写成某个租户，违反 DEF-02 的 fail-closed 要求。
-- ALTER TABLE `chat_session` MODIFY COLUMN `tenant_id` VARCHAR(64) NOT NULL;
-- ALTER TABLE `chat_message` MODIFY COLUMN `tenant_id` VARCHAR(64) NOT NULL;
-- ============================================================================
-- 匿名共享池（owner_id='dev-user'）处置说明：
--   该值由已移除的 app.ai.history.default-owner 产生，历史上代表「任何未带身份的调用方」，
--   因此**不满足可靠归属条件**：既不能归给某个真实租户，也不能归给「公共租户」
--   （那等价于全员可读）。本轮脚本对其保持 NULL＝读取拒绝。
--   若业务确认这些会话可整体废弃，请由决策人先在 chat_session_tenant_backfill_map 之前
--   出具清理单，再另行执行受控 DELETE（本文件不提供 DELETE，避免误删历史证据）。
-- ============================================================================
