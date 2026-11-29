-- ============================================================================
-- 海员培训：尾款优惠（管理员手动减免尾款）
--
-- 支持：多次优惠累计、有效期、优惠到 0 自动结清；
-- 每次优惠写一条记录，财务/客服可追溯。
--
-- 注意：ALTER TABLE 为一次性语句，请勿重复执行；
--       建表 / 通知模板 / 菜单 / 授权均先判断是否存在，可重复执行。
-- 注意：本文件不使用 @变量 / PREPARE，兼容「每条语句单独会话执行」的云 SQL 控制台。
-- ============================================================================

SET NAMES utf8mb4;

-- ========== 1. 报名表：累计尾款优惠 ==========
ALTER TABLE maritime_enrollment
  ADD COLUMN balance_discount_amount DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '累计尾款优惠（元）' AFTER balance_amount;

-- ========== 2. 尾款优惠记录表 ==========
CREATE TABLE IF NOT EXISTS maritime_balance_discount (
  id                BIGINT        NOT NULL AUTO_INCREMENT COMMENT '优惠记录ID',
  enrollment_id     BIGINT        NOT NULL COMMENT '报名ID',
  discount_amount   DECIMAL(10,2) NOT NULL COMMENT '优惠金额（元）',
  reason            VARCHAR(255)  NOT NULL COMMENT '优惠原因',
  operator_id       BIGINT        NOT NULL COMMENT '操作人（系统用户ID）',
  expire_time       DATETIME      DEFAULT NULL COMMENT '优惠截止时间，为空表示长期有效',
  status            VARCHAR(20)   NOT NULL DEFAULT 'ACTIVE' COMMENT '状态（ACTIVE生效/EXPIRED已过期/SETTLED已结算）',
  creator           VARCHAR(64)   NOT NULL DEFAULT '' COMMENT '创建者',
  updater           VARCHAR(64)   NOT NULL DEFAULT '' COMMENT '更新者',
  create_time       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  deleted           TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '逻辑删除（0正常 1删除）',
  tenant_id         BIGINT        NOT NULL DEFAULT 0 COMMENT '租户ID',
  PRIMARY KEY (id),
  INDEX idx_enrollment (enrollment_id, status),
  INDEX idx_status_expire (status, expire_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='尾款优惠记录表';

-- ========== 3. 站内信模板 ==========
INSERT INTO system_notify_template (name, code, nickname, content, type, params, status, remark)
SELECT '尾款优惠通知', 'MARITIME_BALANCE_DISCOUNT', '海员培训',
       '你报名的【{sessionName}】尾款已优惠 {amount} 元，当前应付 {balance} 元。{tip}',
       2, '["sessionName","amount","balance","tip"]', 0, '管理员手动尾款优惠'
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM system_notify_template WHERE code = 'MARITIME_BALANCE_DISCOUNT' AND deleted = 0
);

INSERT INTO system_notify_template (name, code, nickname, content, type, params, status, remark)
SELECT '尾款优惠过期通知', 'MARITIME_BALANCE_DISCOUNT_EXPIRED', '海员培训',
       '你报名的【{sessionName}】尾款优惠已到期，当前应付尾款恢复为 {balance} 元，请尽快完成支付。',
       2, '["sessionName","balance"]', 0, '尾款优惠到期自动失效'
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM system_notify_template WHERE code = 'MARITIME_BALANCE_DISCOUNT_EXPIRED' AND deleted = 0
);

-- ========== 4. 报名管理：尾款优惠按钮权限 ==========
INSERT INTO system_menu (name, permission, type, sort, parent_id, path, icon, component, status)
SELECT '报名尾款优惠', 'maritime:enrollment:balance-discount', 3, 99, m.id, '', '', '', 0
FROM system_menu m
WHERE m.component = 'maritime/enrollment/index' AND m.deleted = 0
  AND NOT EXISTS (
    SELECT 1 FROM system_menu b
    WHERE b.parent_id = m.id AND b.permission = 'maritime:enrollment:balance-discount' AND b.deleted = 0
  );

-- 给已拥有报名管理菜单的角色补授权
INSERT INTO system_role_menu (role_id, menu_id, creator, create_time, updater, update_time, deleted)
SELECT DISTINCT rm.role_id, b.id, '1', NOW(), '1', NOW(), 0
FROM system_role_menu rm
JOIN system_menu m
  ON m.id = rm.menu_id
 AND m.component = 'maritime/enrollment/index'
 AND m.deleted = 0
JOIN system_menu b
  ON b.parent_id = m.id
 AND b.permission = 'maritime:enrollment:balance-discount'
 AND b.deleted = 0
WHERE rm.deleted = 0
  AND NOT EXISTS (
    SELECT 1 FROM system_role_menu x
    WHERE x.role_id = rm.role_id AND x.menu_id = b.id AND x.deleted = 0
  );

-- 超级管理员兜底
INSERT INTO system_role_menu (role_id, menu_id, creator, create_time, updater, update_time, deleted)
SELECT DISTINCT r.id, b.id, '1', NOW(), '1', NOW(), 0
FROM system_role r
JOIN system_menu m
  ON m.component = 'maritime/enrollment/index'
 AND m.deleted = 0
JOIN system_menu b
  ON b.parent_id = m.id
 AND b.permission = 'maritime:enrollment:balance-discount'
 AND b.deleted = 0
WHERE r.code = 'super_admin' AND r.deleted = 0
  AND NOT EXISTS (
    SELECT 1 FROM system_role_menu x
    WHERE x.role_id = r.id AND x.menu_id = b.id AND x.deleted = 0
  );
