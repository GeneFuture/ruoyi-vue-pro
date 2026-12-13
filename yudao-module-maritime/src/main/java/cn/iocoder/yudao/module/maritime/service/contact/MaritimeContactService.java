package cn.iocoder.yudao.module.maritime.service.contact;

import cn.iocoder.yudao.module.maritime.controller.app.contact.vo.AppMaritimeContactConfigRespVO;

/**
 * 海员联系配置 Service
 */
public interface MaritimeContactService {

    /**
     * 获得企业微信客服 / 联系二维码配置
     *
     * @return 联系配置
     */
    AppMaritimeContactConfigRespVO getContactConfig();

}
