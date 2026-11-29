package cn.iocoder.yudao.module.maritime.enums;

import cn.hutool.core.util.EnumUtil;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Objects;

/**
 * 尾款优惠记录状态
 */
@Getter
@AllArgsConstructor
public enum BalanceDiscountStatusEnum {

    ACTIVE("ACTIVE", "生效中"),
    EXPIRED("EXPIRED", "已过期"),
    SETTLED("SETTLED", "已结算");

    private final String status;
    private final String name;

    public static BalanceDiscountStatusEnum getByStatus(String status) {
        return EnumUtil.getBy(BalanceDiscountStatusEnum.class,
                e -> Objects.equals(status, e.getStatus()));
    }

}
