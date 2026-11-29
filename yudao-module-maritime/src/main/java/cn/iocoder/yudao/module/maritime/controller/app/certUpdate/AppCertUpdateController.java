package cn.iocoder.yudao.module.maritime.controller.app.certUpdate;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.maritime.controller.app.certUpdate.vo.AppCertUpdateBatchRespVO;
import cn.iocoder.yudao.module.maritime.controller.app.certUpdate.vo.AppCertUpdateSessionRespVO;
import cn.iocoder.yudao.module.maritime.service.certUpdate.CertUpdateBatchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.annotation.security.PermitAll;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

@Tag(name = "小程序 - 合格证更新")
@RestController
@RequestMapping("/maritime/cert-update/session")
@Validated
public class AppCertUpdateController {

    @Resource
    private CertUpdateBatchService certUpdateBatchService;

    @GetMapping("/current")
    @Operation(summary = "获取当前可报名的合格证更新月班")
    @PermitAll
    public CommonResult<AppCertUpdateSessionRespVO> getCurrentSession() {
        return success(certUpdateBatchService.getCurrentSessionForApp());
    }

    @GetMapping("/list")
    @Operation(summary = "获取可报名的合格证更新月班列表（切换批次）")
    @PermitAll
    public CommonResult<List<AppCertUpdateBatchRespVO>> getSessionList() {
        return success(certUpdateBatchService.getOpenBatchesForApp());
    }

    @GetMapping("/get")
    @Operation(summary = "获取指定合格证更新月班详情")
    @Parameter(name = "id", description = "班期ID", required = true)
    @PermitAll
    public CommonResult<AppCertUpdateSessionRespVO> getSession(@RequestParam("id") Long id) {
        return success(certUpdateBatchService.getSessionForApp(id));
    }

}
