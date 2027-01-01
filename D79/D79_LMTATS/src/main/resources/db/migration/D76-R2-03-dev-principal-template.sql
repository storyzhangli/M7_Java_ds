-- ============================================================================
-- D76-R2-03：开发／验收态身份凭据登记模板（库 ai_db，表 two_auth_principal）
--
-- 为什么需要它：DEF-01 把 app.access.enabled 的配置层默认改为 true 后，
-- /api/v1/** 统一 fail-closed——凭据表为空时**所有**业务请求都会得到
-- 「身份凭据无效或缺失，拒绝访问：AUTH_REQUIRED／AUTH_INVALID」。
-- 这不是缺陷，而是 fail-closed 的正确表现；本地要跑通 HTTP 链路，必须先登记凭据。
--
-- 安全纪律（对齐 schema-two-auth-principal.sql 的在册禁令）：
--   1. 本文件**不含任何真实 token 明文，也不含任何 token 摘要**；
--      SHA-256 由执行时的 SHA2(<LOCAL_DEV_TOKEN>,256) 现算，只存在于会话内；
--   2. <LOCAL_DEV_TOKEN> 必须由操作者本地随机生成（例：openssl rand -hex 32），
--      仅经环境变量传给客户端，禁写入代码、文档、证据件与提交；
--   3. 只 INSERT 本机开发／验收用的合成身份，user_id / tenant_id / dept_id 一律带
--      d76-r2- 前缀，便于识别与清理；
--   4. 生产环境禁止使用本模板：生产凭据由身份系统签发，走受控密钥流程。
--
-- 客户端用法：Authorization: Bearer <LOCAL_DEV_TOKEN>
-- ============================================================================

-- 1. 普通用户身份（租户 t-d76-r2-a，部门 d-d76-r2-a，设备 DEV-D76-R2-A）
INSERT INTO `two_auth_principal`
     (`token_sha256`, `user_id`, `tenant_id`, `dept_id`, `device_scopes`, `role`, `enabled`, `expires_at`)
SELECT SHA2('<LOCAL_DEV_TOKEN_USER>', 256),
       'd76-r2-user', 't-d76-r2-a', 'd-d76-r2-a',
       JSON_ARRAY('DEV-D76-R2-A'), 'USER', 1,
       DATE_ADD(NOW(), INTERVAL 30 DAY)
WHERE NOT EXISTS (SELECT 1 FROM `two_auth_principal` WHERE `user_id` = 'd76-r2-user');

-- 2. 管理员身份（同租户；注意 ADMIN 不 bypass 租户——在册实测口径）
INSERT INTO `two_auth_principal`
     (`token_sha256`, `user_id`, `tenant_id`, `dept_id`, `device_scopes`, `role`, `enabled`, `expires_at`)
SELECT SHA2('<LOCAL_DEV_TOKEN_ADMIN>', 256),
       'd76-r2-admin', 't-d76-r2-a', 'd-d76-r2-a',
       JSON_ARRAY('DEV-D76-R2-A', 'DEV-D76-R2-B'), 'ADMIN', 1,
       DATE_ADD(NOW(), INTERVAL 30 DAY)
WHERE NOT EXISTS (SELECT 1 FROM `two_auth_principal` WHERE `user_id` = 'd76-r2-admin');

-- 3. 第二租户身份（越权测试的「对面」，用于证明跨租户读被拒）
INSERT INTO `two_auth_principal`
     (`token_sha256`, `user_id`, `tenant_id`, `dept_id`, `device_scopes`, `role`, `enabled`, `expires_at`)
SELECT SHA2('<LOCAL_DEV_TOKEN_OTHER>', 256),
       'd76-r2-other', 't-d76-r2-b', 'd-d76-r2-b',
       JSON_ARRAY('DEV-D76-R2-C'), 'USER', 1,
       DATE_ADD(NOW(), INTERVAL 30 DAY)
WHERE NOT EXISTS (SELECT 1 FROM `two_auth_principal` WHERE `user_id` = 'd76-r2-other');

-- 核对（只回显身份轴，不回显 token_sha256，避免摘要进日志）
--   SELECT user_id, tenant_id, dept_id, role, enabled FROM two_auth_principal
--    WHERE user_id LIKE 'd76-r2-%';
-- 清理（验收结束后）
--   DELETE FROM two_auth_principal WHERE user_id LIKE 'd76-r2-%';
