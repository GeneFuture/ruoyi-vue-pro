package cn.iocoder.yudao.module.maritime.controller.admin.certUpdate.vo;

import cn.iocoder.yudao.module.maritime.dal.dataobject.fee.OptionalFeeItem;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理后台 - 合格证更新月班新增/修改 Request VO")
@Data
public class CertUpdateBatchSaveReqVO {

    @Schema(description = "班期ID（新增不传）")
    private Long id;

    @Schema(description = "月班名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "2026年11-12月合格证更新")
    @NotBlank(message = "月班名称不能为空")
    private String sessionName;

    @Schema(description = "开始日期", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "开始日期不能为空")
    private LocalDate startDate;

    @Schema(description = "结束日期", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "结束日期不能为空")
    private LocalDate endDate;

    @Schema(description = "整月报名单上限", requiredMode = Schema.RequiredMode.REQUIRED, example = "30")
    @NotNull(message = "整月报名单上限不能为空")
    @Min(value = 1, message = "整月报名单上限必须大于 0")
    private Integer maxStudents;

    @Schema(description = "状态（DRAFT/OPEN）", requiredMode = Schema.RequiredMode.REQUIRED, example = "OPEN")
    @NotBlank(message = "状态不能为空")
    private String sessionStatus;

    @Schema(description = "证书与日期配置", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotEmpty(message = "请至少配置一个证书项目")
    private List<OptionalFeeItem> items;

    @Schema(description = "退费说明")
    @Size(max = 2000, message = "退费说明长度不能超过 2000 个字符")
    private String refundPolicyText;

    @Schema(description = "学校信息（名称/地址/坐标/概况/住宿/教学），不传表示不配置")
    @Valid
    private CertUpdateVenueVO venue;

    @Schema(description = "更新时间（乐观锁，编辑时传）")
    private LocalDateTime updateTime;

}
