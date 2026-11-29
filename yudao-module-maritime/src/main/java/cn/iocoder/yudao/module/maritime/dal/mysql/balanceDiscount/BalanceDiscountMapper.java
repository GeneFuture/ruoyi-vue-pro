package cn.iocoder.yudao.module.maritime.dal.mysql.balanceDiscount;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.maritime.dal.dataobject.balanceDiscount.BalanceDiscountDO;
import cn.iocoder.yudao.module.maritime.enums.BalanceDiscountStatusEnum;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 尾款优惠记录 Mapper
 */
@Mapper
public interface BalanceDiscountMapper extends BaseMapperX<BalanceDiscountDO> {

    /** 报名的优惠记录，按时间倒序 */
    default List<BalanceDiscountDO> selectListByEnrollmentId(Long enrollmentId) {
        return selectList(new LambdaQueryWrapperX<BalanceDiscountDO>()
                .eq(BalanceDiscountDO::getEnrollmentId, enrollmentId)
                .orderByDesc(BalanceDiscountDO::getId));
    }

    /** 报名当前生效中的优惠 */
    default List<BalanceDiscountDO> selectActiveByEnrollmentId(Long enrollmentId) {
        return selectList(new LambdaQueryWrapperX<BalanceDiscountDO>()
                .eq(BalanceDiscountDO::getEnrollmentId, enrollmentId)
                .eq(BalanceDiscountDO::getStatus, BalanceDiscountStatusEnum.ACTIVE.getStatus())
                .orderByDesc(BalanceDiscountDO::getId));
    }

    /** 已到有效期、待过期的优惠记录 */
    default List<BalanceDiscountDO> selectExpiredActive(LocalDateTime now) {
        return selectList(new LambdaQueryWrapperX<BalanceDiscountDO>()
                .eq(BalanceDiscountDO::getStatus, BalanceDiscountStatusEnum.ACTIVE.getStatus())
                .isNotNull(BalanceDiscountDO::getExpireTime)
                .le(BalanceDiscountDO::getExpireTime, now));
    }

    /** 某报名下所有生效优惠标记为指定状态（尾款支付成功时结算） */
    @Update("UPDATE maritime_balance_discount SET status = #{status} " +
            "WHERE enrollment_id = #{enrollmentId} AND status = 'ACTIVE' AND deleted = 0")
    int updateActiveStatusByEnrollmentId(@Param("enrollmentId") Long enrollmentId,
                                         @Param("status") String status);

}
