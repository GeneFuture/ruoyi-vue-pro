package cn.iocoder.yudao.module.maritime.controller.app.contact.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "用户 APP - 海员联系配置 Response VO")
@Data
public class AppMaritimeContactConfigRespVO {

    @Schema(description = "企业微信 corpId", example = "ww1234567890abcdef")
    private String customerServiceCorpId;

    @Schema(description = "企业微信客服链接", example = "https://work.weixin.qq.com/kfid/kfc123456")
    private String customerServiceUrl;

    @Schema(description = "联系二维码图片 URL", example = "https://example.com/contact-qrcode.png")
    private String contactQrCodeUrl;

}
