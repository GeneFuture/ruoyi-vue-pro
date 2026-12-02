package cn.iocoder.yudao.module.maritime.enums;

import cn.hutool.core.util.EnumUtil;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Objects;

/**
 * 合格证更新 - 时段枚举
 */
@Getter
@AllArgsConstructor
public enum CertUpdatePeriodEnum {

    AM("AM", "上午"),
    PM("PM", "下午"),
    /** 全天：Z01 周四+周五为连续两天课程，日期成对选择 */
    ALL("ALL", "全天");

    private final String period;
    private final String name;

    public static CertUpdatePeriodEnum getByPeriod(String period) {
        return EnumUtil.getBy(CertUpdatePeriodEnum.class,
                e -> Objects.equals(period, e.getPeriod()));
    }

}
