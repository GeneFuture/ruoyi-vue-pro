package cn.iocoder.yudao.module.maritime.controller.admin.certUpdate.vo;

import cn.iocoder.yudao.module.maritime.dal.dataobject.fee.OptionalFeeItem;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

@Schema(description = "管理后台 - 合格证更新日期生成预览 Request VO")
@Data
public class CertUpdateGeneratePreviewReqVO {

    @Schema(description = "开始日期", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "开始日期不能为空")
    private LocalDate startDate;

    @Schema(description = "结束日期", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "结束日期不能为空")
    private LocalDate endDate;

    @Schema(description = "证书项目（沿用当前表单的证书/价格）", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotEmpty(message = "请至少配置一个证书项目")
    private List<OptionalFeeItem> items;

    @Schema(description = "生成规则", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotEmpty(message = "生成规则不能为空")
    private List<Rule> rules;

    @Schema(description = "停开日期")
    private List<LocalDate> closedDates;

    @Data
    public static class Rule {

        @Schema(description = "证书代号", requiredMode = Schema.RequiredMode.REQUIRED, example = "Z01")
        @NotBlank(message = "证书代号不能为空")
        private String code;

        @Schema(description = "星期（1=周一 … 7=周日）", requiredMode = Schema.RequiredMode.REQUIRED, example = "4")
        @NotNull(message = "星期不能为空")
        private Integer weekday;

        @Schema(description = "时段（AM/PM/ALL）", requiredMode = Schema.RequiredMode.REQUIRED, example = "ALL")
        @NotBlank(message = "时段不能为空")
        private String period;

        @Schema(description = "是否启用", example = "true")
        private Boolean enabled;

    }

}
