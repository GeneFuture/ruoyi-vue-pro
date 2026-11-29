-- ============================================================================
-- 海员培训：恢复独立的「退费申请」后台入口
--
-- 背景：退费审核曾合并到「人工处理」菜单，现场反馈找不到退费处理入口。
-- 本脚本只新增一个菜单页面，数据仍复用 REFUND_APPLY 类型的人工处理单，
-- 不新增表、不改退费流程，可与「人工处理」页面并存。
--
-- 可重复执行：菜单/按钮/角色授权均先判断是否存在。
-- 注意：本文件不使用 @变量，兼容「每条语句单独会话执行」的云 SQL 控制台。
-- ============================================================================

SET NAMES utf8mb4;

-- ========== 1. 菜单（父级：「海员培训」目录） ==========
INSERT INTO system_menu (name, permission, type, sort, parent_id, path, icon, component, status, component_name)
SELECT '退费申请', '', 2, 3, p.id, 'refund-apply', '', 'maritime/refundApply/index', 0, 'MaritimeRefundApply'
FROM system_menu p
WHERE p.name = '海员培训' AND p.type = 1 AND p.deleted = 0
  AND NOT EXISTS (
    SELECT 1 FROM system_menu m
    WHERE m.component = 'maritime/refundApply/index' AND m.deleted = 0
  )
ORDER BY p.id
LIMIT 1;

-- ========== 2. 按钮权限（复用人工处理权限，操作的是同一批退费人工单） ==========
INSERT INTO system_menu (name, permission, type, sort, parent_id, path, icon, component, status)
SELECT '退费申请查询', 'maritime:manual-task:query', 3, 1, m.id, '', '', '', 0
FROM system_menu m
WHERE m.component = 'maritime/refundApply/index' AND m.deleted = 0
  AND NOT EXISTS (
    SELECT 1 FROM system_menu b
    WHERE b.parent_id = m.id AND b.permission = 'maritime:manual-task:query' AND b.deleted = 0
  );

INSERT INTO system_menu (name, permission, type, sort, parent_id, path, icon, component, status)
SELECT '退费申请审核', 'maritime:manual-task:update', 3, 2, m.id, '', '', '', 0
FROM system_menu m
WHERE m.component = 'maritime/refundApply/index' AND m.deleted = 0
  AND NOT EXISTS (
    SELECT 1 FROM system_menu b
    WHERE b.parent_id = m.id AND b.permission = 'maritime:manual-task:update' AND b.deleted = 0
  );

-- ========== 3. 角色授权：跟随「人工处理」菜单已有授权 ==========
-- 菜单
INSERT INTO system_role_menu (role_id, menu_id, creator, create_time, updater, update_time, deleted)
SELECT DISTINCT rm.role_id, m.id, '1', NOW(), '1', NOW(), 0
FROM system_role_menu rm
JOIN system_menu src
  ON src.id = rm.menu_id
 AND src.component = 'maritime/manualTask/index'
 AND src.deleted = 0
JOIN system_menu m
  ON m.component = 'maritime/refundApply/index'
 AND m.deleted = 0
WHERE rm.deleted = 0
  AND NOT EXISTS (
    SELECT 1 FROM system_role_menu x
    WHERE x.role_id = rm.role_id AND x.menu_id = m.id AND x.deleted = 0
  );

-- 按钮
INSERT INTO system_role_menu (role_id, menu_id, creator, create_time, updater, update_time, deleted)
SELECT DISTINCT rm.role_id, b.id, '1', NOW(), '1', NOW(), 0
FROM system_role_menu rm
JOIN system_menu src
  ON src.id = rm.menu_id
 AND src.component = 'maritime/manualTask/index'
 AND src.deleted = 0
JOIN system_menu m
  ON m.component = 'maritime/refundApply/index'
 AND m.deleted = 0
JOIN system_menu b
  ON b.parent_id = m.id
 AND b.type = 3
 AND b.deleted = 0
WHERE rm.deleted = 0
  AND NOT EXISTS (
    SELECT 1 FROM system_role_menu x
    WHERE x.role_id = rm.role_id AND x.menu_id = b.id AND x.deleted = 0
  );

-- ========== 4. 超级管理员兜底 ==========
-- 菜单
INSERT INTO system_role_menu (role_id, menu_id, creator, create_time, updater, update_time, deleted)
SELECT DISTINCT r.id, m.id, '1', NOW(), '1', NOW(), 0
FROM system_role r
JOIN system_menu m
  ON m.component = 'maritime/refundApply/index'
 AND m.deleted = 0
WHERE r.code = 'super_admin' AND r.deleted = 0
  AND NOT EXISTS (
    SELECT 1 FROM system_role_menu x
    WHERE x.role_id = r.id AND x.menu_id = m.id AND x.deleted = 0
  );

-- 按钮
INSERT INTO system_role_menu (role_id, menu_id, creator, create_time, updater, update_time, deleted)
SELECT DISTINCT r.id, b.id, '1', NOW(), '1', NOW(), 0
FROM system_role r
JOIN system_menu m
  ON m.component = 'maritime/refundApply/index'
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

-- 说明：页面数据来自 REFUND_APPLY 类型的人工处理单；
-- 退款仍需先在微信商户平台人工完成，再在此登记审核结果。
