package cn.iocoder.yudao.module.maritime.controller.admin.certUpdate.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDate;

@Schema(description = "管理后台 - 合格证更新日期人数统计 Response VO")
@Data
public class CertUpdateDateStatsRespVO {

    @Schema(description = "证书代号", example = "Z01")
    private String code;

    @Schema(description = "证书名称", example = "基本安全更新")
    private String name;

    @Schema(description = "上课日期")
    private LocalDate date;

    @Schema(description = "时段（AM/PM/ALL）")
    private String period;

    @Schema(description = "已选人数（含待支付）")
    private Integer selectedCount;

    @Schema(description = "已支付人数")
    private Integer paidCount;

}
