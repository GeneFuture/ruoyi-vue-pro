package cn.iocoder.yudao.module.maritime.service.balanceDiscount;

import cn.iocoder.yudao.module.maritime.controller.admin.balanceDiscount.vo.BalanceDiscountApplyReqVO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.balanceDiscount.BalanceDiscountDO;

import java.util.List;

/**
 * 尾款优惠 Service 接口
 */
public interface BalanceDiscountService {

    /**
     * 管理员给报名添加一笔尾款优惠
     *
     * @param reqVO      优惠信息
     * @param operatorId 操作人
     * @return 优惠记录ID
     */
    Long applyDiscount(BalanceDiscountApplyReqVO reqVO, Long operatorId);

    /**
     * 获得报名的优惠记录（倒序）
     */
    List<BalanceDiscountDO> getDiscountList(Long enrollmentId);

    /**
     * 获得报名最新一条优惠记录，用于小程序展示
     */
    BalanceDiscountDO getLatestDiscount(Long enrollmentId);

    /**
     * 尾款支付成功：当前生效中的优惠标记为已结算
     */
    void settleByEnrollmentId(Long enrollmentId);

    /**
     * 失效已过有效期的优惠，恢复尾款并通知学员
     *
     * @return 处理的记录数
     */
    int expireDiscounts();

}
