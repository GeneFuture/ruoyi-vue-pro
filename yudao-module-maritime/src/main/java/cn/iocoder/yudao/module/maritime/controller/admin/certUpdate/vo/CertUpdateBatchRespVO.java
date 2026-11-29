package cn.iocoder.yudao.module.maritime.controller.admin.certUpdate.vo;

import cn.iocoder.yudao.module.maritime.dal.dataobject.fee.OptionalFeeItem;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理后台 - 合格证更新月班 Response VO")
@Data
public class CertUpdateBatchRespVO {

    @Schema(description = "班期ID", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long id;

    @Schema(description = "班期编号")
    private String sessionCode;

    @Schema(description = "月班名称")
    private String sessionName;

    @Schema(description = "开始日期")
    private LocalDate startDate;

    @Schema(description = "结束日期")
    private LocalDate endDate;

    @Schema(description = "整月报名单上限")
    private Integer maxStudents;

    @Schema(description = "已报名单数")
    private Integer enrolledCount;

    @Schema(description = "剩余报名单数")
    private Integer remainingCount;

    @Schema(description = "状态（DRAFT/OPEN/CANCELLED）")
    private String sessionStatus;

    @Schema(description = "班期类型")
    private String sessionType;

    @Schema(description = "证书与日期配置")
    private List<OptionalFeeItem> items;

    @Schema(description = "退费说明")
    private String refundPolicyText;

    @Schema(description = "学校信息（未配置时为 null）")
    private CertUpdateVenueVO venue;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间（乐观锁用）")
    private LocalDateTime updateTime;

}
