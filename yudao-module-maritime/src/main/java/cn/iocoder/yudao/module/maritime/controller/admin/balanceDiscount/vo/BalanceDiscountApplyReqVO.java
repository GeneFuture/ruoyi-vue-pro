package cn.iocoder.yudao.module.maritime.controller.admin.balanceDiscount.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Schema(description = "管理后台 - 尾款优惠 Request VO")
@Data
public class BalanceDiscountApplyReqVO {

    @Schema(description = "报名ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotNull(message = "报名ID不能为空")
    private Long enrollmentId;

    @Schema(description = "优惠金额（元）", requiredMode = Schema.RequiredMode.REQUIRED, example = "100.00")
    @NotNull(message = "优惠金额不能为空")
    @DecimalMin(value = "0.01", message = "优惠金额必须大于0")
    private BigDecimal discountAmount;

    @Schema(description = "优惠原因", requiredMode = Schema.RequiredMode.REQUIRED, example = "老学员回馈，鼓励尽快支付尾款")
    @NotBlank(message = "优惠原因不能为空")
    @Size(max = 255, message = "优惠原因不能超过 255 个字符")
    private String reason;

    @Schema(description = "优惠截止时间，不传表示长期有效", example = "2026-12-01 23:59:59")
    @Future(message = "优惠截止时间必须晚于当前时间")
    private LocalDateTime expireTime;

}
