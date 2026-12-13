package cn.iocoder.yudao.module.maritime.controller.app.contact;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore;
import cn.iocoder.yudao.module.maritime.controller.app.contact.vo.AppMaritimeContactConfigRespVO;
import cn.iocoder.yudao.module.maritime.service.contact.MaritimeContactService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.annotation.security.PermitAll;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

@Tag(name = "用户 APP - 海员联系")
@RestController
@RequestMapping("/maritime/contact")
@Validated
public class AppMaritimeContactController {

    @Resource
    private MaritimeContactService maritimeContactService;

    @GetMapping("/config")
    @Operation(summary = "获得企业微信客服 / 联系二维码配置")
    @PermitAll
    @TenantIgnore // 全局配置，不依赖租户；方便浏览器/本地直接访问
    public CommonResult<AppMaritimeContactConfigRespVO> getContactConfig() {
        return success(maritimeContactService.getContactConfig());
    }

}
