package cn.iocoder.yudao.module.maritime.controller.app.certUpdate.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDate;

@Schema(description = "小程序 - 合格证更新月班列表项 Response VO")
@Data
public class AppCertUpdateBatchRespVO {

    @Schema(description = "月班ID", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long id;

    @Schema(description = "月班名称", requiredMode = Schema.RequiredMode.REQUIRED)
    private String title;

    @Schema(description = "开始日期", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDate startDate;

    @Schema(description = "结束日期", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDate endDate;

    @Schema(description = "剩余报名单数", requiredMode = Schema.RequiredMode.REQUIRED)
    private Integer remainingCount;

}
