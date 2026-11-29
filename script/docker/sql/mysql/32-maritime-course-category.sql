-- ============================================================================
-- 海员培训：课程分类管理（树形）
--
-- 1. 新增 maritime_course_category 表（课程类型 / 上级类型 / 排序 / 状态）
-- 2. 课程表新增 category_id，并把旧的 certificate_type 值迁移为顶级分类
-- 3. 新增后台「课程分类」菜单与按钮权限，并给已有课程管理权限的角色补授权
--
-- 兼容说明：
-- - 旧 certificate_type 列保留但改为可空，标记为已废弃，便于回滚/核对；
--   应用已不再读写该列，后续确认无误后可手工 DROP。
-- - 建表 / 分类迁移 / 创建菜单 / 授权均先判断是否存在，可重复执行；
--   ALTER TABLE 为一次性语句，请勿重复执行。
-- - 执行顺序：请在本脚本之前先执行 08、09（课程表与种子数据），再执行本脚本。
-- 注意：本文件不使用 @变量 / PREPARE，兼容「每条语句单独会话执行」的云 SQL 控制台。
-- ============================================================================

SET NAMES utf8mb4;

-- ========== 1. 课程分类表 ==========
CREATE TABLE IF NOT EXISTS maritime_course_category (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '分类ID',
  name        VARCHAR(50)  NOT NULL COMMENT '分类名称',
  parent_id   BIGINT       NOT NULL DEFAULT 0 COMMENT '上级分类ID，0 表示顶级分类',
  sort        INT          NOT NULL DEFAULT 0 COMMENT '显示排序（越小越靠前）',
  status      TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '状态（0停用 1启用）',
  creator     VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '创建者',
  updater     VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '更新者',
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  deleted     TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除（0正常 1删除）',
  tenant_id   BIGINT       NOT NULL DEFAULT 0 COMMENT '租户ID',
  PRIMARY KEY (id),
  INDEX idx_parent_id (parent_id),
  INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='课程分类表';

-- ========== 2. 课程表新增 category_id ==========
ALTER TABLE maritime_course
  ADD COLUMN category_id BIGINT NULL COMMENT '课程分类ID' AFTER name;

-- ========== 3. 把已有证书类型迁移为顶级分类（按租户隔离） ==========
INSERT INTO maritime_course_category (name, parent_id, sort, status, creator, updater, deleted, tenant_id)
SELECT src.certificate_type, 0, 0, 1, '1', '1', 0, src.tenant_id
FROM (
  SELECT DISTINCT tenant_id, certificate_type
  FROM maritime_course
  WHERE certificate_type IS NOT NULL
    AND certificate_type <> ''
) src
WHERE NOT EXISTS (
  SELECT 1 FROM maritime_course_category c
  WHERE c.name = src.certificate_type
    AND c.parent_id = 0
    AND c.tenant_id = src.tenant_id
    AND c.deleted = 0
);

-- 未能匹配到证书类型的课程，统一归入「未分类」（按租户）
INSERT INTO maritime_course_category (name, parent_id, sort, status, creator, updater, deleted, tenant_id)
SELECT '未分类', 0, 9999, 1, '1', '1', 0, t.tenant_id
FROM (
  SELECT DISTINCT tenant_id FROM maritime_course
  WHERE certificate_type IS NULL OR certificate_type = ''
) t
WHERE NOT EXISTS (
  SELECT 1 FROM maritime_course_category c
  WHERE c.name = '未分类'
    AND c.parent_id = 0
    AND c.tenant_id = t.tenant_id
    AND c.deleted = 0
);

-- 回填课程分类（按旧证书类型名称匹配顶级分类，租户需一致）
UPDATE maritime_course c
JOIN maritime_course_category cat
  ON cat.name = c.certificate_type
 AND cat.parent_id = 0
 AND cat.tenant_id = c.tenant_id
 AND cat.deleted = 0
SET c.category_id = cat.id
WHERE c.category_id IS NULL
  AND c.certificate_type IS NOT NULL
  AND c.certificate_type <> '';

-- 仍未匹配到的（历史脏数据）归入「未分类」
UPDATE maritime_course c
JOIN maritime_course_category cat
  ON cat.name = '未分类'
 AND cat.parent_id = 0
 AND cat.tenant_id = c.tenant_id
 AND cat.deleted = 0
SET c.category_id = cat.id
WHERE c.category_id IS NULL;

-- ========== 4. category_id 调整为 NOT NULL，并补索引 ==========
ALTER TABLE maritime_course
  MODIFY COLUMN category_id BIGINT NOT NULL COMMENT '课程分类ID';

ALTER TABLE maritime_course ADD INDEX idx_category_id (category_id);

-- ========== 5. 旧证书类型列改为可空（已废弃，保留用于回滚核对） ==========
ALTER TABLE maritime_course
  MODIFY COLUMN certificate_type VARCHAR(50) NULL DEFAULT NULL COMMENT '【已废弃】证书类型，改用 category_id';

-- ========== 6. 后台菜单 ==========
-- 菜单
INSERT INTO system_menu (name, permission, type, sort, parent_id, path, icon, component, status, component_name)
SELECT '课程分类管理', '', 2, 11, p.id, 'course-category', '', 'maritime/courseCategory/index', 0, 'MaritimeCourseCategory'
FROM system_menu p
WHERE p.name = '海员培训' AND p.type = 1 AND p.deleted = 0
  AND NOT EXISTS (
    SELECT 1 FROM system_menu m
    WHERE m.component = 'maritime/courseCategory/index' AND m.deleted = 0
  )
ORDER BY p.id
LIMIT 1;

-- 按钮权限
INSERT INTO system_menu (name, permission, type, sort, parent_id, path, icon, component, status)
SELECT '课程分类查询', 'maritime:course-category:query', 3, 1, m.id, '', '', '', 0
FROM system_menu m
WHERE m.component = 'maritime/courseCategory/index' AND m.deleted = 0
  AND NOT EXISTS (
    SELECT 1 FROM system_menu b
    WHERE b.parent_id = m.id AND b.permission = 'maritime:course-category:query' AND b.deleted = 0
  );

INSERT INTO system_menu (name, permission, type, sort, parent_id, path, icon, component, status)
SELECT '课程分类新增', 'maritime:course-category:create', 3, 2, m.id, '', '', '', 0
FROM system_menu m
WHERE m.component = 'maritime/courseCategory/index' AND m.deleted = 0
  AND NOT EXISTS (
    SELECT 1 FROM system_menu b
    WHERE b.parent_id = m.id AND b.permission = 'maritime:course-category:create' AND b.deleted = 0
  );

INSERT INTO system_menu (name, permission, type, sort, parent_id, path, icon, component, status)
SELECT '课程分类修改', 'maritime:course-category:update', 3, 3, m.id, '', '', '', 0
FROM system_menu m
WHERE m.component = 'maritime/courseCategory/index' AND m.deleted = 0
  AND NOT EXISTS (
    SELECT 1 FROM system_menu b
    WHERE b.parent_id = m.id AND b.permission = 'maritime:course-category:update' AND b.deleted = 0
  );

INSERT INTO system_menu (name, permission, type, sort, parent_id, path, icon, component, status)
SELECT '课程分类删除', 'maritime:course-category:delete', 3, 4, m.id, '', '', '', 0
FROM system_menu m
WHERE m.component = 'maritime/courseCategory/index' AND m.deleted = 0
  AND NOT EXISTS (
    SELECT 1 FROM system_menu b
    WHERE b.parent_id = m.id AND b.permission = 'maritime:course-category:delete' AND b.deleted = 0
  );

-- ========== 7. 给已有「课程 / 班期查询」权限的角色补授权 ==========
INSERT INTO system_role_menu (role_id, menu_id, creator, create_time, updater, update_time, deleted)
SELECT DISTINCT rm.role_id, m.id, '1', NOW(), '1', NOW(), 0
FROM system_role_menu rm
JOIN system_menu perm
  ON perm.id = rm.menu_id
 AND perm.permission IN ('maritime:course:query', 'maritime:course-session:query')
 AND perm.deleted = 0
JOIN system_menu cat
  ON cat.component = 'maritime/courseCategory/index'
 AND cat.deleted = 0
JOIN system_menu m
  ON (m.id = cat.id OR m.parent_id = cat.id)
 AND m.deleted = 0
WHERE rm.deleted = 0
  AND NOT EXISTS (
    SELECT 1 FROM system_role_menu x
    WHERE x.role_id = rm.role_id AND x.menu_id = m.id AND x.deleted = 0
  );

-- 超级管理员兜底
INSERT INTO system_role_menu (role_id, menu_id, creator, create_time, updater, update_time, deleted)
SELECT DISTINCT r.id, m.id, '1', NOW(), '1', NOW(), 0
FROM system_role r
JOIN system_menu cat
  ON cat.component = 'maritime/courseCategory/index'
 AND cat.deleted = 0
JOIN system_menu m
  ON (m.id = cat.id OR m.parent_id = cat.id)
 AND m.deleted = 0
WHERE r.code = 'super_admin' AND r.deleted = 0
  AND NOT EXISTS (
    SELECT 1 FROM system_role_menu x
    WHERE x.role_id = r.id AND x.menu_id = m.id AND x.deleted = 0
  );
