package cn.iocoder.yudao.module.maritime.dal.dataobject.balanceDiscount;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.module.maritime.enums.BalanceDiscountStatusEnum;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 尾款优惠记录 DO
 *
 * 每次管理员给学员减免尾款写一条记录；优惠可累计，支持有效期。
 */
@TableName("maritime_balance_discount")
@KeySequence("maritime_balance_discount_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BalanceDiscountDO extends BaseDO {

    @TableId
    private Long id;

    /**
     * 报名ID
     */
    private Long enrollmentId;

    /**
     * 优惠金额（元）
     */
    private BigDecimal discountAmount;

    /**
     * 优惠原因
     */
    private String reason;

    /**
     * 操作人（系统用户ID）
     */
    private Long operatorId;

    /**
     * 优惠截止时间，为空表示长期有效
     */
    private LocalDateTime expireTime;

    /**
     * 状态
     *
     * 枚举 {@link BalanceDiscountStatusEnum}
     */
    private String status;

}
