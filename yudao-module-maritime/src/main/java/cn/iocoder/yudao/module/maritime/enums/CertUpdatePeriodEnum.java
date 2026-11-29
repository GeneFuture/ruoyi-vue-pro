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
    PM("PM", "下午");

    private final String period;
    private final String name;

    public static CertUpdatePeriodEnum getByPeriod(String period) {
        return EnumUtil.getBy(CertUpdatePeriodEnum.class,
                e -> Objects.equals(period, e.getPeriod()));
    }

}
