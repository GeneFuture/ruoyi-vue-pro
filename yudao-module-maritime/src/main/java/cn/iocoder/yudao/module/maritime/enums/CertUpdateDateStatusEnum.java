package cn.iocoder.yudao.module.maritime.enums;

import cn.hutool.core.util.EnumUtil;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Objects;

/**
 * 合格证更新 - 日期选项状态枚举
 */
@Getter
@AllArgsConstructor
public enum CertUpdateDateStatusEnum {

    OPEN("OPEN", "开放"),
    CLOSED("CLOSED", "关闭");

    private final String status;
    private final String name;

    public static CertUpdateDateStatusEnum getByStatus(String status) {
        return EnumUtil.getBy(CertUpdateDateStatusEnum.class,
                e -> Objects.equals(status, e.getStatus()));
    }

}
