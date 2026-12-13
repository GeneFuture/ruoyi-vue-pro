-- 海员培训 - 企业微信联系配置
-- 后台「基础设施 -> 配置管理」也可直接新增，这里提供初始化脚本（可重复执行）。
-- 参数值需要运营按实际企业微信信息填写。

INSERT INTO `infra_config` (`category`, `type`, `name`, `config_key`, `value`, `visible`, `remark`,
                            `creator`, `create_time`, `updater`, `update_time`, `deleted`)
SELECT '海员培训', 2, '企业微信客服 corpId', 'maritime.wecom.customer-service.corp-id', '', b'1',
       '企业微信管理后台 -> 我的企业 -> 企业信息 -> 企业ID（ww 开头）',
       '1', NOW(), '1', NOW(), b'0'
WHERE NOT EXISTS (SELECT 1 FROM `infra_config`
                  WHERE `config_key` = 'maritime.wecom.customer-service.corp-id' AND `deleted` = b'0');

INSERT INTO `infra_config` (`category`, `type`, `name`, `config_key`, `value`, `visible`, `remark`,
                            `creator`, `create_time`, `updater`, `update_time`, `deleted`)
SELECT '海员培训', 2, '企业微信客服链接', 'maritime.wecom.customer-service.url', '', b'1',
       '企业微信管理后台 -> 微信客服 -> 客服账号 -> 客服链接（https://work.weixin.qq.com/kfid/...）',
       '1', NOW(), '1', NOW(), b'0'
WHERE NOT EXISTS (SELECT 1 FROM `infra_config`
                  WHERE `config_key` = 'maritime.wecom.customer-service.url' AND `deleted` = b'0');

INSERT INTO `infra_config` (`category`, `type`, `name`, `config_key`, `value`, `visible`, `remark`,
                            `creator`, `create_time`, `updater`, `update_time`, `deleted`)
SELECT '海员培训', 2, '联系二维码图片 URL', 'maritime.wecom.contact-qrcode-url', '', b'1',
       '企业微信「客户联系 -> 联系我」生成的二维码，上传到文件服务后的 HTTPS 图片地址',
       '1', NOW(), '1', NOW(), b'0'
WHERE NOT EXISTS (SELECT 1 FROM `infra_config`
                  WHERE `config_key` = 'maritime.wecom.contact-qrcode-url' AND `deleted` = b'0');
