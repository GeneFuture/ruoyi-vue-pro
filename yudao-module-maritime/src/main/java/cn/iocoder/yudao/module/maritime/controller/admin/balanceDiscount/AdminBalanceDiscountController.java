package cn.iocoder.yudao.module.maritime.controller.admin.balanceDiscount;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.module.maritime.controller.admin.balanceDiscount.vo.BalanceDiscountApplyReqVO;
import cn.iocoder.yudao.module.maritime.controller.admin.balanceDiscount.vo.BalanceDiscountRespVO;
import cn.iocoder.yudao.module.maritime.service.balanceDiscount.BalanceDiscountService;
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

@Tag(name = "管理后台 - 报名尾款优惠")
@RestController
@RequestMapping("/maritime/enrollment/balance-discount")
@Validated
public class AdminBalanceDiscountController {

    @Resource
    private BalanceDiscountService balanceDiscountService;

    @PostMapping("/create")
    @Operation(summary = "给报名添加尾款优惠")
    @PreAuthorize("@ss.hasPermission('maritime:enrollment:balance-discount')")
    public CommonResult<Long> createBalanceDiscount(@Valid @RequestBody BalanceDiscountApplyReqVO reqVO) {
        return success(balanceDiscountService.applyDiscount(reqVO, SecurityFrameworkUtils.getLoginUserId()));
    }

    @GetMapping("/list")
    @Operation(summary = "获得报名的尾款优惠记录")
    @Parameter(name = "enrollmentId", description = "报名ID", required = true)
    @PreAuthorize("@ss.hasPermission('maritime:enrollment:query')")
    public CommonResult<List<BalanceDiscountRespVO>> getBalanceDiscountList(
            @RequestParam("enrollmentId") Long enrollmentId) {
        return success(BeanUtils.toBean(balanceDiscountService.getDiscountList(enrollmentId),
                BalanceDiscountRespVO.class));
    }

}
