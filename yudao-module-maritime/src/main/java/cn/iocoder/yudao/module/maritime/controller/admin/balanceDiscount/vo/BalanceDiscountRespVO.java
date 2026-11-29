package cn.iocoder.yudao.module.maritime.controller.admin.balanceDiscount.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Schema(description = "管理后台 - 尾款优惠记录 Response VO")
@Data
public class BalanceDiscountRespVO {

    @Schema(description = "优惠记录ID", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long id;

    @Schema(description = "报名ID", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long enrollmentId;

    @Schema(description = "优惠金额（元）", requiredMode = Schema.RequiredMode.REQUIRED)
    private BigDecimal discountAmount;

    @Schema(description = "优惠原因", requiredMode = Schema.RequiredMode.REQUIRED)
    private String reason;

    @Schema(description = "操作人（系统用户ID）", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long operatorId;

    @Schema(description = "优惠截止时间，为空表示长期有效")
    private LocalDateTime expireTime;

    @Schema(description = "状态（ACTIVE生效中/EXPIRED已过期/SETTLED已结算）", requiredMode = Schema.RequiredMode.REQUIRED)
    private String status;

    @Schema(description = "创建时间", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}
