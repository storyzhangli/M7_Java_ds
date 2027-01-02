-- ============================================================================
-- D76-R2-01 回滚：移除 chat_session / chat_message 的归属列与索引
-- 触发条件：仅当决定放弃本轮租户隔离改造时使用；回滚后 DEF-02 重新置 OPEN。
-- 影响面：丢弃 tenant_id / dept_id 列值（不影响 owner_id、正文、序号等既有列）。
-- 幂等性：先探测 information_schema，列／索引不存在时跳过。
-- ============================================================================

-- 1. 先删索引（MySQL 不允许 DROP COLUMN 时残留依赖该列的索引语义歧义）
SET @sql := IF(EXISTS(SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'chat_session'
          AND INDEX_NAME = 'idx_owner_tenant_recent'),
    'ALTER TABLE `chat_session` DROP INDEX `idx_owner_tenant_recent`', 'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

SET @sql := IF(EXISTS(SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'chat_message'
          AND INDEX_NAME = 'idx_session_tenant_sequence'),
    'ALTER TABLE `chat_message` DROP INDEX `idx_session_tenant_sequence`', 'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- 2. 再删列
SET @sql := IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'chat_session' AND COLUMN_NAME = 'tenant_id'),
    'ALTER TABLE `chat_session` DROP COLUMN `tenant_id`', 'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

SET @sql := IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'chat_session' AND COLUMN_NAME = 'dept_id'),
    'ALTER TABLE `chat_session` DROP COLUMN `dept_id`', 'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

SET @sql := IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'chat_message' AND COLUMN_NAME = 'tenant_id'),
    'ALTER TABLE `chat_message` DROP COLUMN `tenant_id`', 'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

SET @sql := IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'chat_message' AND COLUMN_NAME = 'dept_id'),
    'ALTER TABLE `chat_message` DROP COLUMN `dept_id`', 'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- 3. 回滚核对（应为 0 行）
--   SELECT TABLE_NAME, COLUMN_NAME FROM information_schema.COLUMNS
--    WHERE TABLE_SCHEMA = DATABASE() AND COLUMN_NAME IN ('tenant_id','dept_id')
--      AND TABLE_NAME IN ('chat_session','chat_message');
