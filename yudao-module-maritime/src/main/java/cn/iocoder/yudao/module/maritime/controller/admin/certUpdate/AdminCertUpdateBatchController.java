package cn.iocoder.yudao.module.maritime.controller.admin.certUpdate;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.maritime.controller.admin.certUpdate.vo.*;
import cn.iocoder.yudao.module.maritime.service.certUpdate.CertUpdateBatchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 合格证更新月班")
@RestController
@RequestMapping("/maritime/cert-update/batch")
@Validated
public class AdminCertUpdateBatchController {

    @Resource
    private CertUpdateBatchService certUpdateBatchService;

    @PostMapping("/create")
    @Operation(summary = "创建合格证更新月班")
    @PreAuthorize("@ss.hasPermission('maritime:cert-update:create')")
    public CommonResult<Long> createBatch(@Valid @RequestBody CertUpdateBatchSaveReqVO reqVO) {
        return success(certUpdateBatchService.createBatch(reqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新合格证更新月班")
    @PreAuthorize("@ss.hasPermission('maritime:cert-update:update')")
    public CommonResult<Boolean> updateBatch(@Valid @RequestBody CertUpdateBatchSaveReqVO reqVO) {
        certUpdateBatchService.updateBatch(reqVO);
        return success(true);
    }

    @PostMapping("/close")
    @Operation(summary = "关闭合格证更新月班")
    @Parameter(name = "id", description = "班期ID", required = true)
    @PreAuthorize("@ss.hasPermission('maritime:cert-update:close')")
    public CommonResult<Boolean> closeBatch(@RequestParam("id") Long id) {
        certUpdateBatchService.closeBatch(id);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得合格证更新月班详情")
    @Parameter(name = "id", description = "班期ID", required = true)
    @PreAuthorize("@ss.hasPermission('maritime:cert-update:query')")
    public CommonResult<CertUpdateBatchRespVO> getBatch(@RequestParam("id") Long id) {
        return success(certUpdateBatchService.getBatch(id));
    }

    @GetMapping("/page")
    @Operation(summary = "获得合格证更新月班分页")
    @PreAuthorize("@ss.hasPermission('maritime:cert-update:query')")
    public CommonResult<PageResult<CertUpdateBatchRespVO>> getBatchPage(
            @Valid CertUpdateBatchPageReqVO reqVO) {
        return success(certUpdateBatchService.getBatchPage(reqVO));
    }

    @PostMapping("/generate-preview")
    @Operation(summary = "按规则生成日期预览（不落库）")
    @PreAuthorize("@ss.hasPermission('maritime:cert-update:update')")
    public CommonResult<CertUpdateGeneratePreviewRespVO> generatePreview(
            @Valid @RequestBody CertUpdateGeneratePreviewReqVO reqVO) {
        return success(certUpdateBatchService.generatePreview(reqVO));
    }

    @PostMapping("/copy")
    @Operation(summary = "复制上一月")
    @PreAuthorize("@ss.hasPermission('maritime:cert-update:create')")
    public CommonResult<Long> copyBatch(@Valid @RequestBody CertUpdateBatchCopyReqVO reqVO) {
        return success(certUpdateBatchService.copyBatch(reqVO));
    }

    @GetMapping("/date-stats")
    @Operation(summary = "获得每个日期的已选/已支付人数")
    @Parameter(name = "id", description = "班期ID", required = true)
    @PreAuthorize("@ss.hasPermission('maritime:cert-update:query')")
    public CommonResult<List<CertUpdateDateStatsRespVO>> getDateStats(@RequestParam("id") Long id) {
        return success(certUpdateBatchService.getDateStats(id));
    }

}
