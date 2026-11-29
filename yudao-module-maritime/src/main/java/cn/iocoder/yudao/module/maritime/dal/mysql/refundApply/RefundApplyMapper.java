package cn.iocoder.yudao.module.maritime.dal.mysql.refundApply;

import java.time.LocalDate;
import java.util.*;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.maritime.dal.dataobject.refundApply.RefundApplyDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import cn.iocoder.yudao.module.maritime.controller.admin.refundApply.vo.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 退费申请 Mapper
 *
 * @author Gene Ye
 */
@Mapper
public interface RefundApplyMapper extends BaseMapperX<RefundApplyDO> {

    default PageResult<RefundApplyDO> selectPage(RefundApplyPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<RefundApplyDO>()
                .eqIfPresent(RefundApplyDO::getEnrollmentId, reqVO.getEnrollmentId())
                .eqIfPresent(RefundApplyDO::getOrderId, reqVO.getOrderId())
                .eqIfPresent(RefundApplyDO::getMemberId, reqVO.getMemberId())
                .eqIfPresent(RefundApplyDO::getApplyReason, reqVO.getApplyReason())
                .eqIfPresent(RefundApplyDO::getRefundAmount, reqVO.getRefundAmount())
                .eqIfPresent(RefundApplyDO::getApplyStatus, reqVO.getApplyStatus())
                .eqIfPresent(RefundApplyDO::getAdminRemark, reqVO.getAdminRemark())
                .betweenIfPresent(RefundApplyDO::getApproveTime, reqVO.getApproveTime())
                .eqIfPresent(RefundApplyDO::getApproverId, reqVO.getApproverId())
                .eqIfPresent(RefundApplyDO::getPayRefundId, reqVO.getPayRefundId())
                .betweenIfPresent(RefundApplyDO::getRefundTime, reqVO.getRefundTime())
                .betweenIfPresent(RefundApplyDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(RefundApplyDO::getId));
    }

    /** 查报名下的活跃退费申请（PENDING/APPROVED/REFUNDED，用于防重复提交） */
    default RefundApplyDO selectActiveByEnrollmentId(Long enrollmentId) {
        return selectOne(new LambdaQueryWrapperX<RefundApplyDO>()
                .eq(RefundApplyDO::getEnrollmentId, enrollmentId)
                .in(RefundApplyDO::getApplyStatus, "PENDING", "APPROVED", "REFUNDED"));
    }

    /** 查报名下待审核的退费申请 */
    default RefundApplyDO selectPendingByEnrollmentId(Long enrollmentId) {
        return selectOne(new LambdaQueryWrapperX<RefundApplyDO>()
                .eq(RefundApplyDO::getEnrollmentId, enrollmentId)
                .eq(RefundApplyDO::getApplyStatus, "PENDING"));
    }

    /** 查报名下最新一条退费申请（含已拒绝/已退款，用于小程序展示退费进度） */
    default RefundApplyDO selectLatestByEnrollmentId(Long enrollmentId) {
        List<RefundApplyDO> list = selectList(new LambdaQueryWrapperX<RefundApplyDO>()
                .eq(RefundApplyDO::getEnrollmentId, enrollmentId)
                .orderByDesc(RefundApplyDO::getId)
                .last("LIMIT 1"));
        return list.isEmpty() ? null : list.get(0);
    }

    /** 批量查报名下最新一条退费申请：enrollmentId -> 最新申请 */
    default Map<Long, RefundApplyDO> selectLatestMapByEnrollmentIds(Collection<Long> enrollmentIds) {
        if (enrollmentIds == null || enrollmentIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<RefundApplyDO> list = selectList(new LambdaQueryWrapperX<RefundApplyDO>()
                .in(RefundApplyDO::getEnrollmentId, enrollmentIds)
                .orderByDesc(RefundApplyDO::getId));
        Map<Long, RefundApplyDO> result = new HashMap<>();
        for (RefundApplyDO apply : list) {
            result.putIfAbsent(apply.getEnrollmentId(), apply);
        }
        return result;
    }

    /** 开课 7 天窗口内是否存在退费申请（用于结算检查） */
    @Select("SELECT COUNT(*) > 0 FROM maritime_refund_apply " +
            "WHERE enrollment_id = #{enrollmentId} AND deleted = 0 AND create_time < #{beforeDate}")
    boolean existsByEnrollmentIdAndCreateTimeBefore(@Param("enrollmentId") Long enrollmentId,
                                                    @Param("beforeDate") LocalDate beforeDate);

    /** 统计指定状态的退费申请数（Dashboard 待办用） */
    @Select("SELECT COUNT(*) FROM maritime_refund_apply WHERE apply_status = #{status} AND deleted = 0")
    int countByApplyStatus(@Param("status") String status);

    /** 统计指定时间段内已退款金额合计（财务汇总用） */
    @Select("SELECT COALESCE(SUM(refund_amount), 0) FROM maritime_refund_apply " +
            "WHERE apply_status = 'REFUNDED' AND refund_time >= #{start} AND refund_time <= #{end} AND deleted = 0")
    BigDecimal sumRefundedAmountByRefundTimeBetween(@Param("start") LocalDateTime start,
                                                    @Param("end") LocalDateTime end);

    /** 按退款到账日期汇总资金流出（资金流水页用） */
    @Select("SELECT DATE(refund_time) AS statDate, " +
            "COALESCE(SUM(refund_amount), 0) AS refundAmount, " +
            "COUNT(*) AS refundCount " +
            "FROM maritime_refund_apply " +
            "WHERE apply_status = 'REFUNDED' AND deleted = 0 " +
            "AND refund_time >= #{start} AND refund_time < #{end} " +
            "GROUP BY DATE(refund_time) ORDER BY statDate")
    List<Map<String, Object>> sumRefundedAmountGroupByDateBetween(@Param("start") LocalDateTime start,
                                                                  @Param("end") LocalDateTime end);

    /** 按班期 + 退款到账时间汇总月度退款（财务汇总班期明细用，口径与总退款一致） */
    @Select("SELECT e.session_id AS sessionId, COALESCE(SUM(r.refund_amount), 0) AS total " +
            "FROM maritime_refund_apply r " +
            "INNER JOIN maritime_enrollment e ON e.id = r.enrollment_id AND e.deleted = 0 " +
            "WHERE r.apply_status = 'REFUNDED' AND r.deleted = 0 " +
            "AND r.refund_time >= #{start} AND r.refund_time <= #{end} " +
            "GROUP BY e.session_id")
    List<Map<String, Object>> sumRefundedAmountGroupBySessionBetween(@Param("start") LocalDateTime start,
                                                                    @Param("end") LocalDateTime end);

    /**
     * CAS 更新申请状态：只有 PENDING 才能流转，防止审核/拒绝并发重复处理
     *
     * @return 影响行数，0 表示已被其他操作处理
     */
    @Update("UPDATE maritime_refund_apply SET apply_status = #{newStatus} " +
            "WHERE id = #{id} AND apply_status = 'PENDING' AND deleted = 0")
    int updateStatusIfPending(@Param("id") Long id, @Param("newStatus") String newStatus);

}