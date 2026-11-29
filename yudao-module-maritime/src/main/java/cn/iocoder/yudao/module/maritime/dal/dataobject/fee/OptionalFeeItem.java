package cn.iocoder.yudao.module.maritime.dal.dataobject.fee;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * 合格证更新 - 可选证书费用项
 *
 * 存在费用模板与班期费用配置的 optional_fee_items JSON 列上：
 * - 模板只配 code/name/amount/courseId；
 * - 班期配置在此基础上增加 dateOptions（当月可报名日期）。
 *
 * 示例：
 * [{"code":"Z01","name":"基本安全更新","amount":400,"courseId":6,
 *   "dateOptions":[{"date":"2026-11-26","period":"AM","status":"OPEN"}]}]
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OptionalFeeItem {

    @Schema(description = "证书代号", example = "Z01")
    private String code;

    @Schema(description = "证书名称", example = "基本安全更新")
    private String name;

    @Schema(description = "金额（元）", example = "400")
    private BigDecimal amount;

    @Schema(description = "关联课程ID，仅用于展示课程封面/详情", example = "6")
    private Long courseId;

    @Schema(description = "是否在报名页展示", example = "true")
    private Boolean enabled;

    @Schema(description = "当月可报名日期；模板中为空")
    private List<OptionalFeeDateOption> dateOptions;

}
