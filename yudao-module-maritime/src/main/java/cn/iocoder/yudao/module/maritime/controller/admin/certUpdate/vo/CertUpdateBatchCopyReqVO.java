package cn.iocoder.yudao.module.maritime.controller.admin.certUpdate.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

@Schema(description = "管理后台 - 复制合格证更新月班 Request VO")
@Data
public class CertUpdateBatchCopyReqVO {

    @Schema(description = "源月班ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "源月班ID不能为空")
    private Long sourceId;

    @Schema(description = "新开始日期", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "新开始日期不能为空")
    private LocalDate startDate;

    @Schema(description = "新结束日期", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "新结束日期不能为空")
    private LocalDate endDate;

    @Schema(description = "新月班名称（不传则沿用源名称）")
    private String sessionName;

}
