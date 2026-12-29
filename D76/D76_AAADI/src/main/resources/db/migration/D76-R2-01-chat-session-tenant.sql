-- ============================================================================
-- D76-R2-01：chat_session / chat_message 归属列增量（MySQL 8.x / 9.x，库 ai_db）
-- 背景：DEF-02 要求会话面所有读写使用可信租户条件，而两表此前只有 owner_id。
--
-- 幂等性（实测口径，勿凭文档印象）：
--   * 本机 MySQL 9.7.0-commercial **不支持** `ADD COLUMN IF NOT EXISTS`
--     （该语法属 MariaDB；R2 首次真实执行时报 1064，故本件改为探测式建列）；
--   * `CREATE INDEX`／`ADD INDEX` 同样不支持 IF NOT EXISTS；
--   * 统一形制＝information_schema 探测 ＋ PREPARE/EXECUTE 动态语句：
--     列已存在时执行 `SELECT 1`，重复执行不报错、不改数据。
--   参照：《MySQL 8.0 Reference Manual | MySQL 8.0 参考手册（ALTER TABLE 语法）》：
--   https://dev.mysql.com/doc/refman/8.0/en/alter-table.html
--
-- 可逆性：完全可逆，回滚见同目录 D76-R2-01-rollback.sql（DROP COLUMN 仅丢列值，
--         不触碰 owner_id／正文等既有列）。
-- 明确不做的事（防止把「未知」伪装成「已归属」）：
--   1) 不把新列设为 NOT NULL，也不设 DEFAULT —— 存量行必须保持 NULL＝未归属；
--   2) 不在本脚本内做任何 UPDATE 回填 —— 回填是独立脚本且必须逐批核对；
--   3) 不删除、不改名、不收紧任何既有列或索引。
-- 执行前置条件（见 docs/evidence/D76/migration/ddl-and-backfill.md）：
--   * 记录执行前后 chat_session／chat_message 行数（本脚本必须保持行数不变）；
--   * 本脚本只操作 chat_session、chat_message 两个获批对象。
-- 追加可空列在 InnoDB 走 INSTANT 算法（仅改元数据，不重写存量行）：
--   执行前后 `SELECT COUNT(*)` 必须相等，本代真实执行已按该口径核对。
-- ============================================================================

-- ---------------------------------------------------------------------------
-- 第 1 段：chat_session 租户/部门列
-- ---------------------------------------------------------------------------
SET @sql_cs_tenant := IF(
        (SELECT COUNT(*) FROM information_schema.COLUMNS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'chat_session'
            AND COLUMN_NAME = 'tenant_id') = 0,
        'ALTER TABLE `chat_session` ADD COLUMN `tenant_id` VARCHAR(64) NULL COMMENT ''归属租户，服务端可信上下文写入；NULL=未归属禁读'' AFTER `owner_id`',
        'SELECT 1');
PREPARE st_cs_tenant FROM @sql_cs_tenant;
EXECUTE st_cs_tenant;
DEALLOCATE PREPARE st_cs_tenant;

SET @sql_cs_dept := IF(
        (SELECT COUNT(*) FROM information_schema.COLUMNS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'chat_session'
            AND COLUMN_NAME = 'dept_id') = 0,
        'ALTER TABLE `chat_session` ADD COLUMN `dept_id` VARCHAR(64) NULL COMMENT ''归属部门，服务端可信上下文写入；可空'' AFTER `tenant_id`',
        'SELECT 1');
PREPARE st_cs_dept FROM @sql_cs_dept;
EXECUTE st_cs_dept;
DEALLOCATE PREPARE st_cs_dept;

-- ---------------------------------------------------------------------------
-- 第 2 段：chat_message 冗余归属列
-- 理由：存在「仅按 session_id 直查消息」的位点（上下文窗口、分页、取号），
--       消息侧带列才能把租户条件压到同一条 SQL，而不是先查会话再拼条件。
-- ---------------------------------------------------------------------------
SET @sql_cm_tenant := IF(
        (SELECT COUNT(*) FROM information_schema.COLUMNS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'chat_message'
            AND COLUMN_NAME = 'tenant_id') = 0,
        'ALTER TABLE `chat_message` ADD COLUMN `tenant_id` VARCHAR(64) NULL COMMENT ''归属租户冗余列，与所属会话一致；NULL=未归属禁读'' AFTER `owner_id`',
        'SELECT 1');
PREPARE st_cm_tenant FROM @sql_cm_tenant;
EXECUTE st_cm_tenant;
DEALLOCATE PREPARE st_cm_tenant;

SET @sql_cm_dept := IF(
        (SELECT COUNT(*) FROM information_schema.COLUMNS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'chat_message'
            AND COLUMN_NAME = 'dept_id') = 0,
        'ALTER TABLE `chat_message` ADD COLUMN `dept_id` VARCHAR(64) NULL COMMENT ''归属部门冗余列，与所属会话一致；可空'' AFTER `tenant_id`',
        'SELECT 1');
PREPARE st_cm_dept FROM @sql_cm_dept;
EXECUTE st_cm_dept;
DEALLOCATE PREPARE st_cm_dept;

-- ---------------------------------------------------------------------------
-- 第 3 段：索引增量（与 schema-chat-history.sql 的新装库终态一致）
-- 租户条件进入会话列表与消息分页的热路径，无覆盖索引即等于「加安全性、掉性能」。
-- ---------------------------------------------------------------------------
SET @sql_idx_session := IF(
        (SELECT COUNT(*) FROM information_schema.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'chat_session'
            AND INDEX_NAME = 'idx_owner_tenant_recent') = 0,
        'ALTER TABLE `chat_session` ADD INDEX `idx_owner_tenant_recent` (`owner_id`, `tenant_id`, `last_message_at`)',
        'SELECT 1');
PREPARE stmt_idx_session FROM @sql_idx_session;
EXECUTE stmt_idx_session;
DEALLOCATE PREPARE stmt_idx_session;

SET @sql_idx_message := IF(
        (SELECT COUNT(*) FROM information_schema.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'chat_message'
            AND INDEX_NAME = 'idx_session_tenant_sequence') = 0,
        'ALTER TABLE `chat_message` ADD INDEX `idx_session_tenant_sequence` (`session_id`, `tenant_id`, `sequence_no`)',
        'SELECT 1');
PREPARE stmt_idx_message FROM @sql_idx_message;
EXECUTE stmt_idx_message;
DEALLOCATE PREPARE stmt_idx_message;

-- ---------------------------------------------------------------------------
-- 第 4 段（只读）执行后核对：三条都必须给出「未归属＝原行数」才算通过
-- ---------------------------------------------------------------------------
SELECT COUNT(*) AS total_rows, COUNT(tenant_id) AS attributed_rows,
       COUNT(*) - COUNT(tenant_id) AS unattributed_rows
  FROM chat_session;

SELECT COUNT(*) AS total_rows, COUNT(tenant_id) AS attributed_rows,
       COUNT(*) - COUNT(tenant_id) AS unattributed_rows
  FROM chat_message;

SELECT TABLE_NAME, COLUMN_NAME, IS_NULLABLE, COLUMN_TYPE
  FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE()
   AND TABLE_NAME IN ('chat_session', 'chat_message')
   AND COLUMN_NAME IN ('tenant_id', 'dept_id')
 ORDER BY TABLE_NAME, COLUMN_NAME;
