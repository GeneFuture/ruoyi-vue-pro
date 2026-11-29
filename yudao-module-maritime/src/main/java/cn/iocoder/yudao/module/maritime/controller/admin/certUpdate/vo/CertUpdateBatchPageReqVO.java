package cn.iocoder.yudao.module.maritime.controller.admin.certUpdate.vo;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static cn.iocoder.yudao.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 合格证更新月班分页 Request VO")
@Data
public class CertUpdateBatchPageReqVO extends PageParam {

    @Schema(description = "月班名称", example = "2026年11-12月合格证更新")
    private String name;

    @Schema(description = "状态（DRAFT/OPEN/CANCELLED）", example = "OPEN")
    private String sessionStatus;

    @Schema(description = "开班日期范围")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate[] startDate;

    @Schema(description = "创建时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

}
