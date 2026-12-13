package cn.iocoder.yudao.module.maritime.service.contact;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.module.infra.api.config.ConfigApi;
import cn.iocoder.yudao.module.maritime.controller.app.contact.vo.AppMaritimeContactConfigRespVO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

/**
 * 海员联系配置 Service 实现类
 *
 * 配置存在「基础设施 -> 配置管理」的系统参数中，便于运营随时调整，无需发版。
 */
@Slf4j
@Service
@Validated
public class MaritimeContactServiceImpl implements MaritimeContactService {

    private static final String CONFIG_KEY_CORP_ID = "maritime.wecom.customer-service.corp-id";
    private static final String CONFIG_KEY_SERVICE_URL = "maritime.wecom.customer-service.url";
    private static final String CONFIG_KEY_QR_CODE_URL = "maritime.wecom.contact-qrcode-url";

    @Resource
    private ConfigApi configApi;

    @Override
    public AppMaritimeContactConfigRespVO getContactConfig() {
        AppMaritimeContactConfigRespVO config = new AppMaritimeContactConfigRespVO();
        config.setCustomerServiceCorpId(getConfigValue(CONFIG_KEY_CORP_ID));
        config.setCustomerServiceUrl(getConfigValue(CONFIG_KEY_SERVICE_URL));
        config.setContactQrCodeUrl(getConfigValue(CONFIG_KEY_QR_CODE_URL));
        return config;
    }

    private String getConfigValue(String key) {
        String value = configApi.getConfigValueByKey(key);
        return StrUtil.isBlank(value) ? null : value.trim();
    }

}
