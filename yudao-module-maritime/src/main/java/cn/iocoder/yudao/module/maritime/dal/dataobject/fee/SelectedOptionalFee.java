package cn.iocoder.yudao.module.maritime.dal.dataobject.fee;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 合格证更新 - 报名单上的选中项快照
 *
 * 存 maritime_enrollment.selected_optional_fees，保证后台后续调价/改日期
 * 不影响已生成订单。date 用 YYYY-MM-DD 字符串存储，原因同
 * {@link OptionalFeeDateOption}。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SelectedOptionalFee {

    @Schema(description = "证书代号", example = "Z01")
    private String code;

    @Schema(description = "证书名称", example = "基本安全更新")
    private String name;

    @Schema(description = "单项金额（元）", example = "400")
    private BigDecimal amount;

    @Schema(description = "上课日期（YYYY-MM-DD）", example = "2026-11-26")
    private String date;

    @Schema(description = "结束日期（2 天课程使用，YYYY-MM-DD；单日课程为空）", example = "2026-11-27")
    private String endDate;

    @Schema(description = "时段：AM 上午 / PM 下午 / ALL 全天", example = "ALL")
    private String period;

}
