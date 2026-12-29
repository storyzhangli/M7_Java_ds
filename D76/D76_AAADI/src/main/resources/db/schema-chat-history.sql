-- ============================================================================
-- D17 对话历史持久化表 DDL（MySQL 8.x / 9.x，InnoDB，utf8mb4）
-- 可安全重复执行：CREATE TABLE IF NOT EXISTS，不会删除或覆盖任何已有数据。
-- 库：ai_db
-- 职责：chat_session 存会话元数据；chat_message 存完整消息（Chat History）。
-- 送入模型的有限上下文窗口（Chat Memory）由应用层从 chat_message 实时选取，不另建表。
-- 回滚见技术文档：DROP TABLE IF EXISTS chat_message; DROP TABLE IF EXISTS chat_session;
--
-- D76-R2／DEF-02 增量：两表新增 `tenant_id`／`dept_id` 归属列（可空）。
--   * 语义：NULL＝「未归属」，应用侧读取一律拒绝（fail-closed），绝不视为公共可读；
--   * 本文件只描述**新装库**终态；已存在库的列增量见
--     src/main/resources/db/migration/D76-R2-01-chat-session-tenant.sql，
--     历史数据归属回填见同目录 D76-R2-02-chat-session-backfill.sql；
--   * 不将列改为 NOT NULL：存量行必然为 NULL，强约束会把「未归属」这一事实
--     伪装成「已归属」，归属清理完成前禁止收紧（见回填脚本注释的第二段脚本）。
-- ============================================================================

CREATE TABLE IF NOT EXISTS `chat_session` (
    `id`               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '代理主键',
    `session_id`       VARCHAR(64)  NOT NULL COMMENT '业务会话标识，服务端生成，UUID 去横线',
    `owner_id`         VARCHAR(64)  NOT NULL DEFAULT 'dev-user' COMMENT '开发归属标识，非生产鉴权',
    `tenant_id`        VARCHAR(64)  NULL COMMENT '归属租户，服务端可信上下文写入；NULL=未归属禁读',
    `dept_id`          VARCHAR(64)  NULL COMMENT '归属部门，服务端可信上下文写入；可空',
    `scene`            VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '角色场景，普通链路为空串',
    `title`            VARCHAR(200) NOT NULL DEFAULT '' COMMENT '会话标题，首条用户消息安全截断',
    `template_id`      VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '角色链路绑定模板标识',
    `template_version` INT          NOT NULL DEFAULT 0 COMMENT '绑定时刻模板版本',
    `status`           VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE' COMMENT '会话状态：ACTIVE/CLOSED',
    `created_at`       DATETIME     NOT NULL COMMENT '创建时间',
    `updated_at`       DATETIME     NOT NULL COMMENT '更新时间',
    `last_message_at`  DATETIME     NOT NULL COMMENT '最近消息时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_session_id` (`session_id`),
    KEY `idx_owner_status` (`owner_id`, `status`, `last_message_at`),
    -- R2／DEF-02：会话分页与归属校验按 (owner_id, tenant_id, last_message_at) 命中
    KEY `idx_owner_tenant_recent` (`owner_id`, `tenant_id`, `last_message_at`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '对话会话表（D17 历史持久化；D76-R2 补租户/部门归属列）';

CREATE TABLE IF NOT EXISTS `chat_message` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '代理主键',
    `session_id`    VARCHAR(64)  NOT NULL COMMENT '所属会话业务标识',
    `owner_id`      VARCHAR(64)  NOT NULL COMMENT '开发归属标识，冗余便于隔离校验',
    `tenant_id`     VARCHAR(64)  NULL COMMENT '归属租户冗余列，与所属会话一致；NULL=未归属禁读',
    `dept_id`       VARCHAR(64)  NULL COMMENT '归属部门冗余列，与所属会话一致；可空',
    `sequence_no`   INT          NOT NULL COMMENT '会话内单调递增序号，从1开始',
    `role`          VARCHAR(16)  NOT NULL COMMENT '消息角色：user/assistant',
    `content`       TEXT         NOT NULL COMMENT '消息正文',
    `status`        VARCHAR(16)  NOT NULL COMMENT '消息状态：PENDING/COMPLETED/FAILED/INTERRUPTED',
    `model_name`    VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '产出消息的模型名',
    `error_code`    VARCHAR(32)  NOT NULL DEFAULT '' COMMENT '失败/中断错误码',
    `error_message` VARCHAR(500) NOT NULL DEFAULT '' COMMENT '安全错误摘要，不含堆栈与密钥',
    `created_at`    DATETIME     NOT NULL COMMENT '落库时间',
    `updated_at`    DATETIME     NOT NULL COMMENT '状态变更时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_session_sequence` (`session_id`, `sequence_no`),
    KEY `idx_session_status` (`session_id`, `status`, `sequence_no`),
    -- R2／DEF-02：消息位点带租户条件后的覆盖索引（取号、上下文窗口、分页）
    KEY `idx_session_tenant_sequence` (`session_id`, `tenant_id`, `sequence_no`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '对话消息表（D17 完整历史 Chat History；D76-R2 补租户/部门冗余列）';
