package cn.iocoder.yudao.module.maritime.dal.dataobject.fee;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 合格证更新 - 证书的可报名日期选项
 *
 * date 用 YYYY-MM-DD 字符串存储：MyBatis Plus 的 JacksonTypeHandler 默认未注册
 * JSR310 模块，直接用 LocalDate 会导致 JSON 字段序列化失败。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OptionalFeeDateOption {

    @Schema(description = "上课日期（YYYY-MM-DD）", example = "2026-11-26")
    private String date;

    @Schema(description = "时段：AM 上午 / PM 下午", example = "AM")
    private String period;

    @Schema(description = "状态：OPEN 开放 / CLOSED 关闭", example = "OPEN")
    private String status;

}
