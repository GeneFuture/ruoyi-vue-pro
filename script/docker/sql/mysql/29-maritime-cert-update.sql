-- =====================================================================
-- 29-maritime-cert-update.sql
-- 合格证更新（方案 A：月班 + 可选证书费用项）
--
-- 1. maritime_course_session 新增 session_type
-- 2. maritime_fee_template / maritime_session_fee_config 新增 optional_fee_items
-- 3. maritime_enrollment 新增 selected_optional_fees
-- 4. 新增「合格证更新」后台菜单与权限
--
-- 执行顺序：全新环境先执行 08、09，再执行本文件；已在运行的环境直接执行本文件。
-- 注意：DDL 部分为一次性语句，请勿重复执行（MySQL 8 不支持 ADD COLUMN IF NOT EXISTS）；
--       菜单部分已做存在判断，可安全重复执行。
-- 注意：本文件不使用 @变量 / PREPARE，兼容「每条语句单独会话执行」的云 SQL 控制台。
-- 执行前请确保客户端字符集为 utf8mb4。
-- =====================================================================
SET NAMES utf8mb4;

-- ========== 1. 班期类型 ==========
ALTER TABLE maritime_course_session
  ADD COLUMN session_type VARCHAR(20) NOT NULL DEFAULT 'NORMAL' COMMENT '班期类型（NORMAL普通/CERT_UPDATE合格证更新）' AFTER course_id;

-- ========== 2. 班期类型索引 ==========
ALTER TABLE maritime_course_session ADD INDEX idx_session_type (session_type);

-- ========== 3. 费用模板：可选证书 ==========
ALTER TABLE maritime_fee_template
  ADD COLUMN optional_fee_items JSON DEFAULT NULL COMMENT '合格证更新可选证书费用项（[{"code":"Z01","name":"基本安全更新","amount":400,"courseId":6}]）' AFTER extra_fee_items;

-- ========== 4. 班期费用配置：可选证书 + 日期 ==========
ALTER TABLE maritime_session_fee_config
  ADD COLUMN optional_fee_items JSON DEFAULT NULL COMMENT '合格证更新可选证书费用项（含当月 dateOptions）' AFTER extra_fee_items;

-- ========== 5. 报名单：选中项快照 ==========
ALTER TABLE maritime_enrollment
  ADD COLUMN selected_optional_fees JSON DEFAULT NULL COMMENT '合格证更新选中项快照（[{code,name,amount,date,period}]）' AFTER cancel_reason;

-- ========== 6. 后台菜单与权限 ==========
-- 父级为「海员培训」目录，按其实际菜单 ID 挂载
INSERT INTO system_menu (name, permission, type, sort, parent_id, path, icon, component, status, component_name)
SELECT '合格证更新', '', 2, 6, p.id, 'cert-update', '', 'maritime/certUpdate/index', 0, 'CertUpdateBatch'
FROM system_menu p
WHERE p.name = '海员培训' AND p.type = 1 AND p.deleted = 0
  AND NOT EXISTS (
    SELECT 1 FROM system_menu m
    WHERE m.component = 'maritime/certUpdate/index' AND m.deleted = 0
  )
ORDER BY p.id
LIMIT 1;

INSERT INTO system_menu (name, permission, type, sort, parent_id, path, icon, component, status)
SELECT '月班查询', 'maritime:cert-update:query', 3, 1, m.id, '', '', '', 0
FROM system_menu m
WHERE m.component = 'maritime/certUpdate/index' AND m.deleted = 0
  AND NOT EXISTS (
    SELECT 1 FROM system_menu b
    WHERE b.parent_id = m.id AND b.permission = 'maritime:cert-update:query' AND b.deleted = 0
  );

INSERT INTO system_menu (name, permission, type, sort, parent_id, path, icon, component, status)
SELECT '月班创建', 'maritime:cert-update:create', 3, 2, m.id, '', '', '', 0
FROM system_menu m
WHERE m.component = 'maritime/certUpdate/index' AND m.deleted = 0
  AND NOT EXISTS (
    SELECT 1 FROM system_menu b
    WHERE b.parent_id = m.id AND b.permission = 'maritime:cert-update:create' AND b.deleted = 0
  );

INSERT INTO system_menu (name, permission, type, sort, parent_id, path, icon, component, status)
SELECT '月班更新', 'maritime:cert-update:update', 3, 3, m.id, '', '', '', 0
FROM system_menu m
WHERE m.component = 'maritime/certUpdate/index' AND m.deleted = 0
  AND NOT EXISTS (
    SELECT 1 FROM system_menu b
    WHERE b.parent_id = m.id AND b.permission = 'maritime:cert-update:update' AND b.deleted = 0
  );

INSERT INTO system_menu (name, permission, type, sort, parent_id, path, icon, component, status)
SELECT '月班关闭', 'maritime:cert-update:close', 3, 4, m.id, '', '', '', 0
FROM system_menu m
WHERE m.component = 'maritime/certUpdate/index' AND m.deleted = 0
  AND NOT EXISTS (
    SELECT 1 FROM system_menu b
    WHERE b.parent_id = m.id AND b.permission = 'maritime:cert-update:close' AND b.deleted = 0
  );

-- 超级管理员兜底
INSERT INTO system_role_menu (role_id, menu_id, creator, create_time, updater, update_time, deleted)
SELECT DISTINCT r.id, m.id, '1', NOW(), '1', NOW(), 0
FROM system_role r
JOIN system_menu m
  ON m.component = 'maritime/certUpdate/index'
 AND m.deleted = 0
WHERE r.code = 'super_admin' AND r.deleted = 0
  AND NOT EXISTS (
    SELECT 1 FROM system_role_menu x
    WHERE x.role_id = r.id AND x.menu_id = m.id AND x.deleted = 0
  );

INSERT INTO system_role_menu (role_id, menu_id, creator, create_time, updater, update_time, deleted)
SELECT DISTINCT r.id, b.id, '1', NOW(), '1', NOW(), 0
FROM system_role r
JOIN system_menu m
  ON m.component = 'maritime/certUpdate/index'
 AND m.deleted = 0
JOIN system_menu b
  ON b.parent_id = m.id
 AND b.type = 3
 AND b.deleted = 0
WHERE r.code = 'super_admin' AND r.deleted = 0
  AND NOT EXISTS (
    SELECT 1 FROM system_role_menu x
    WHERE x.role_id = r.id AND x.menu_id = b.id AND x.deleted = 0
  );

-- 说明：
-- 1. 首次上线可在后台「海员培训 → 合格证更新 → 新建」创建 11/25–12/25 月班，
--    使用「按规则生成」生成 20 个日期，再点击「开放」。
-- 2. 如需 SQL 种子，请复制后台生成后的 optional_fee_items JSON，
--    写入 maritime_session_fee_config 对应行，避免手写日期出错。
