-- ============================================================================
-- 海员培训：修复班期附属配置重复软删除时的唯一键冲突
--
-- 问题：maritime_session_fee_config / maritime_session_venue 上的
--       UNIQUE KEY uk_session_id (session_id, deleted) 每个班期只允许存在
--       一条已删除记录。出现「删除 → 重新创建 → 再删除」时，第二次软删除会报：
--       Duplicate entry 'x-1' for key 'uk_session_id'
--
-- 方案：改为「生成列」唯一约束：
--       active_session_id 在未删除时等于 session_id，已删除时为 NULL；
--       MySQL 唯一索引允许多个 NULL，因此可以保留多条历史删除记录，
--       同时仍然保证同一班期只有一条未删除记录。
--
-- 注意：ALTER TABLE 为一次性语句，请勿重复执行。
-- 注意：本文件不使用 @变量 / PREPARE，兼容每条语句单独会话执行的云 SQL 控制台。
--
-- 执行前可检查是否存在同一班期的多条未删除记录（有则需先人工清理）：
-- SELECT session_id, COUNT(*) FROM maritime_session_fee_config
--  WHERE deleted = 0 GROUP BY session_id HAVING COUNT(*) > 1;
-- SELECT session_id, COUNT(*) FROM maritime_session_venue
--  WHERE deleted = 0 GROUP BY session_id HAVING COUNT(*) > 1;
-- ============================================================================

SET NAMES utf8mb4;

-- ========== 1. 班期费用配置 ==========
ALTER TABLE maritime_session_fee_config
  DROP INDEX uk_session_id,
  ADD COLUMN active_session_id BIGINT
    GENERATED ALWAYS AS (IF(deleted = 0, session_id, NULL)) STORED
    COMMENT '仅未删除行等于 session_id（用于唯一约束，业务不读写）',
  ADD UNIQUE INDEX uk_active_session_id (active_session_id),
  ADD INDEX idx_session_id (session_id);

-- ========== 2. 班期场地信息 ==========
ALTER TABLE maritime_session_venue
  DROP INDEX uk_session_id,
  ADD COLUMN active_session_id BIGINT
    GENERATED ALWAYS AS (IF(deleted = 0, session_id, NULL)) STORED
    COMMENT '仅未删除行等于 session_id（用于唯一约束，业务不读写）',
  ADD UNIQUE INDEX uk_active_session_id (active_session_id),
  ADD INDEX idx_session_id (session_id);

-- 说明：
-- 1. 已存在的历史删除记录无需清理，active_session_id 为 NULL 不会参与唯一约束；
-- 2. 业务代码无需修改，MyBatis-Plus 的软删除 UPDATE 会自动重算生成列；
-- 3. 如需回滚：
--    ALTER TABLE maritime_session_fee_config
--      DROP INDEX uk_active_session_id, DROP INDEX idx_session_id,
--      DROP COLUMN active_session_id,
--      ADD UNIQUE INDEX uk_session_id (session_id, deleted);
--    （回滚前需先物理清理同班期的多余删除记录，否则唯一键会冲突）
