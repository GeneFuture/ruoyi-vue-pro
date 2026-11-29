package cn.iocoder.yudao.module.maritime.service.balanceDiscount;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.module.maritime.controller.admin.balanceDiscount.vo.BalanceDiscountApplyReqVO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.balanceDiscount.BalanceDiscountDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.enrollment.EnrollmentDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.enrollmentOrder.EnrollmentOrderDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.manualTask.ManualTaskDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.session.CourseSessionDO;
import cn.iocoder.yudao.module.maritime.dal.mysql.balanceDiscount.BalanceDiscountMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.enrollment.EnrollmentMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.enrollmentOrder.EnrollmentOrderMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.session.CourseSessionMapper;
import cn.iocoder.yudao.module.maritime.enums.BalanceDiscountStatusEnum;
import cn.iocoder.yudao.module.maritime.enums.EnrollmentStatusEnum;
import cn.iocoder.yudao.module.maritime.enums.ManualTaskTypeEnum;
import cn.iocoder.yudao.module.maritime.enums.OrderStatusEnum;
import cn.iocoder.yudao.module.maritime.enums.OrderTypeEnum;
import cn.iocoder.yudao.module.maritime.service.manualTask.ManualTaskService;
import cn.iocoder.yudao.module.maritime.service.notify.MaritimeNotifyService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.maritime.enums.ErrorCodeConstants.*;

/**
 * 尾款优惠 Service 实现类
 */
@Slf4j
@Service
@Validated
public class BalanceDiscountServiceImpl implements BalanceDiscountService {

    private static final DateTimeFormatter EXPIRE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @Resource
    private BalanceDiscountMapper balanceDiscountMapper;

    @Resource
    private EnrollmentMapper enrollmentMapper;

    @Resource
    private EnrollmentOrderMapper enrollmentOrderMapper;

    @Resource
    private CourseSessionMapper courseSessionMapper;

    @Resource
    private ManualTaskService manualTaskService;

    @Resource
    private MaritimeNotifyService maritimeNotifyService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long applyDiscount(BalanceDiscountApplyReqVO reqVO, Long operatorId) {
        // 1. 锁定报名行，避免与拼团成团、支付回调并发改乱余额
        EnrollmentDO enrollment = enrollmentMapper.selectByIdForUpdate(reqVO.getEnrollmentId());
        if (enrollment == null) {
            throw exception(ENROLLMENT_NOT_EXISTS);
        }
        String status = enrollment.getEnrollmentStatus();
        if (!EnrollmentStatusEnum.DEPOSITED.getStatus().equals(status)
                && !EnrollmentStatusEnum.MANUAL_PROCESSING.getStatus().equals(status)) {
            throw exception(BALANCE_DISCOUNT_NOT_ALLOWED);
        }
        // 尾款逾期的人工处理单允许继续优惠；退费等其它人工单不允许
        if (EnrollmentStatusEnum.MANUAL_PROCESSING.getStatus().equals(status)) {
            ManualTaskDO openTask = manualTaskService.getOpenTask(enrollment.getId());
            if (openTask == null
                    || !ManualTaskTypeEnum.BALANCE_OVERDUE.getType().equals(openTask.getTaskType())) {
                throw exception(BALANCE_DISCOUNT_NOT_ALLOWED);
            }
        }
        // 必须有已支付的定金（全款报名没有定金，不产生尾款）
        EnrollmentOrderDO depositOrder = enrollmentOrderMapper.selectByEnrollmentIdAndTypeAndStatus(
                enrollment.getId(), OrderTypeEnum.DEPOSIT.getType(), OrderStatusEnum.PAID.getStatus());
        if (depositOrder == null) {
            throw exception(BALANCE_NOT_REQUIRED);
        }
        BigDecimal balance = nvl(enrollment.getBalanceAmount());
        if (balance.compareTo(BigDecimal.ZERO) <= 0) {
            throw exception(BALANCE_NOT_REQUIRED);
        }
        BigDecimal discountAmount = reqVO.getDiscountAmount();
        if (discountAmount.compareTo(balance) > 0) {
            throw exception(BALANCE_DISCOUNT_EXCEEDED);
        }

        // 2. 已生成微信支付单时金额无法安全变更，避免页面新价、实际旧价
        EnrollmentOrderDO balanceOrder = enrollmentOrderMapper.selectByEnrollmentIdAndType(
                enrollment.getId(), OrderTypeEnum.BALANCE.getType());
        if (balanceOrder != null && OrderStatusEnum.PAID.getStatus().equals(balanceOrder.getOrderStatus())) {
            throw exception(BALANCE_NOT_REQUIRED);
        }
        if (balanceOrder != null
                && OrderStatusEnum.PENDING.getStatus().equals(balanceOrder.getOrderStatus())
                && balanceOrder.getPayOrderId() != null) {
            throw exception(BALANCE_DISCOUNT_PAY_ORDER_CREATED);
        }

        // 3. 优惠到 0 视为结清，不再设置有效期
        BigDecimal newBalance = balance.subtract(discountAmount);
        boolean settled = newBalance.compareTo(BigDecimal.ZERO) <= 0;
        if (settled) {
            newBalance = BigDecimal.ZERO;
        }

        BalanceDiscountDO record = BalanceDiscountDO.builder()
                .enrollmentId(enrollment.getId())
                .discountAmount(discountAmount)
                .reason(reqVO.getReason())
                .operatorId(operatorId)
                .expireTime(settled ? null : reqVO.getExpireTime())
                .status(settled ? BalanceDiscountStatusEnum.SETTLED.getStatus()
                        : BalanceDiscountStatusEnum.ACTIVE.getStatus())
                .build();
        balanceDiscountMapper.insert(record);

        // 4. 更新报名余额与累计优惠
        EnrollmentDO update = new EnrollmentDO();
        update.setId(enrollment.getId());
        update.setBalanceAmount(newBalance);
        update.setBalanceDiscountAmount(nvl(enrollment.getBalanceDiscountAmount()).add(discountAmount));
        if (settled) {
            update.setEnrollmentStatus(EnrollmentStatusEnum.PAID_OFF.getStatus());
        }
        enrollmentMapper.updateById(update);

        // 5. 同步未生成支付单的尾款订单金额；结清时关闭待支付订单
        if (balanceOrder != null && OrderStatusEnum.PENDING.getStatus().equals(balanceOrder.getOrderStatus())) {
            EnrollmentOrderDO orderUpdate = new EnrollmentOrderDO();
            orderUpdate.setId(balanceOrder.getId());
            orderUpdate.setAmount(newBalance);
            if (settled) {
                orderUpdate.setOrderStatus(OrderStatusEnum.CLOSED.getStatus());
            }
            enrollmentOrderMapper.updateById(orderUpdate);
        }
        if (settled) {
            manualTaskService.closeOpenTask(enrollment.getId(),
                    ManualTaskTypeEnum.BALANCE_OVERDUE.getType(), "尾款优惠结清", operatorId);
        }

        // 6. 通知学员（失败不影响优惠生效）
        String sessionName = getSessionName(enrollment.getSessionId());
        String tip = settled ? "尾款已结清，无需支付。"
                : reqVO.getExpireTime() != null
                ? "请在 " + reqVO.getExpireTime().format(EXPIRE_TIME_FORMATTER) + " 前完成支付。"
                : "请尽快完成支付。";
        try {
            maritimeNotifyService.sendBalanceDiscount(enrollment.getMemberId(), sessionName,
                    money(discountAmount), money(newBalance), tip);
        } catch (Exception e) {
            log.warn("[applyDiscount] 尾款优惠通知发送失败, enrollmentId={}", enrollment.getId(), e);
        }
        log.info("[applyDiscount] 尾款优惠, enrollmentId={}, amount={}, newBalance={}, settled={}, operator={}",
                enrollment.getId(), discountAmount, newBalance, settled, operatorId);
        return record.getId();
    }

    @Override
    public List<BalanceDiscountDO> getDiscountList(Long enrollmentId) {
        return balanceDiscountMapper.selectListByEnrollmentId(enrollmentId);
    }

    @Override
    public BalanceDiscountDO getLatestDiscount(Long enrollmentId) {
        List<BalanceDiscountDO> list = balanceDiscountMapper.selectListByEnrollmentId(enrollmentId);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public void settleByEnrollmentId(Long enrollmentId) {
        balanceDiscountMapper.updateActiveStatusByEnrollmentId(enrollmentId,
                BalanceDiscountStatusEnum.SETTLED.getStatus());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int expireDiscounts() {
        LocalDateTime now = LocalDateTime.now();
        List<BalanceDiscountDO> expiredList = balanceDiscountMapper.selectExpiredActive(now);
        int count = 0;
        for (BalanceDiscountDO record : expiredList) {
            try {
                if (expireOne(record)) {
                    count++;
                }
            } catch (Exception e) {
                log.error("[expireDiscounts] 优惠过期处理失败, recordId={}", record.getId(), e);
            }
        }
        return count;
    }

    /**
     * 处理单条过期优惠：
     * 已支付尾款 → 标记已结算；有已生成支付单的待支付尾款 → 本轮跳过；否则恢复尾款并通知。
     */
    private boolean expireOne(BalanceDiscountDO record) {
        EnrollmentDO enrollment = enrollmentMapper.selectByIdForUpdate(record.getEnrollmentId());
        if (enrollment == null) {
            markStatus(record.getId(), BalanceDiscountStatusEnum.EXPIRED);
            return true;
        }
        EnrollmentOrderDO balanceOrder = enrollmentOrderMapper.selectByEnrollmentIdAndType(
                enrollment.getId(), OrderTypeEnum.BALANCE.getType());
        if (balanceOrder != null && OrderStatusEnum.PAID.getStatus().equals(balanceOrder.getOrderStatus())) {
            markStatus(record.getId(), BalanceDiscountStatusEnum.SETTLED);
            return true;
        }
        String status = enrollment.getEnrollmentStatus();
        if (!EnrollmentStatusEnum.DEPOSITED.getStatus().equals(status)
                && !EnrollmentStatusEnum.MANUAL_PROCESSING.getStatus().equals(status)) {
            // 已取消/已结班等状态不再恢复尾款
            markStatus(record.getId(), BalanceDiscountStatusEnum.EXPIRED);
            return true;
        }
        if (balanceOrder != null
                && OrderStatusEnum.PENDING.getStatus().equals(balanceOrder.getOrderStatus())
                && balanceOrder.getPayOrderId() != null) {
            // 支付单已生成，金额无法变更；等支付单关闭后的下一轮再处理
            log.info("[expireOne] 尾款支付单已生成，暂不恢复尾款, enrollmentId={}", enrollment.getId());
            return false;
        }

        BigDecimal restored = nvl(enrollment.getBalanceAmount()).add(record.getDiscountAmount());
        EnrollmentDO update = new EnrollmentDO();
        update.setId(enrollment.getId());
        update.setBalanceAmount(restored);
        update.setBalanceDiscountAmount(nvl(enrollment.getBalanceDiscountAmount())
                .subtract(record.getDiscountAmount()).max(BigDecimal.ZERO));
        enrollmentMapper.updateById(update);
        if (balanceOrder != null && OrderStatusEnum.PENDING.getStatus().equals(balanceOrder.getOrderStatus())) {
            EnrollmentOrderDO orderUpdate = new EnrollmentOrderDO();
            orderUpdate.setId(balanceOrder.getId());
            orderUpdate.setAmount(restored);
            enrollmentOrderMapper.updateById(orderUpdate);
        }
        markStatus(record.getId(), BalanceDiscountStatusEnum.EXPIRED);
        try {
            maritimeNotifyService.sendBalanceDiscountExpired(enrollment.getMemberId(),
                    getSessionName(enrollment.getSessionId()), money(restored));
        } catch (Exception e) {
            log.warn("[expireOne] 优惠过期通知发送失败, enrollmentId={}", enrollment.getId(), e);
        }
        log.info("[expireOne] 尾款优惠过期, enrollmentId={}, recordId={}, restoredBalance={}",
                enrollment.getId(), record.getId(), restored);
        return true;
    }

    private void markStatus(Long id, BalanceDiscountStatusEnum status) {
        BalanceDiscountDO update = new BalanceDiscountDO();
        update.setId(id);
        update.setStatus(status.getStatus());
        balanceDiscountMapper.updateById(update);
    }

    private String getSessionName(Long sessionId) {
        CourseSessionDO session = sessionId != null ? courseSessionMapper.selectById(sessionId) : null;
        return session != null ? StrUtil.blankToDefault(session.getSessionName(), "海员培训班期") : "海员培训班期";
    }

    private BigDecimal nvl(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private String money(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }

}
