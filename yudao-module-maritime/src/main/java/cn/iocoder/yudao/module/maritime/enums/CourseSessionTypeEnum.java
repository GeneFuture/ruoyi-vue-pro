package cn.iocoder.yudao.module.maritime.enums;

import cn.hutool.core.util.EnumUtil;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Objects;

/**
 * 班期类型枚举
 */
@Getter
@AllArgsConstructor
public enum CourseSessionTypeEnum {

    NORMAL("NORMAL", "普通班期"),
    CERT_UPDATE("CERT_UPDATE", "合格证更新月班");

    private final String type;
    private final String name;

    public static CourseSessionTypeEnum getByType(String type) {
        return EnumUtil.getBy(CourseSessionTypeEnum.class,
                e -> Objects.equals(type, e.getType()));
    }

}
