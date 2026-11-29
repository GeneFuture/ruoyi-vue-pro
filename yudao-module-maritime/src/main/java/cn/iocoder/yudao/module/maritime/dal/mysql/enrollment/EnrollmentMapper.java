package cn.iocoder.yudao.module.maritime.dal.mysql.enrollment;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.maritime.dal.dataobject.enrollment.EnrollmentDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import cn.iocoder.yudao.module.maritime.controller.admin.enrollment.vo.*;
import cn.iocoder.yudao.framework.mybatis.core.type.EncryptTypeHandler;
import java.time.LocalDateTime;

/**
 * 报名管理 Mapper
 *
 * @author Gene Ye
 */
@Mapper
public interface EnrollmentMapper extends BaseMapperX<EnrollmentDO> {

    /**
     * 统计指定状态集合的报名数量（首页"累计学员"统计：已付定金及以上的报名）
     */
    default int countByStatuses(Collection<String> statuses) {
        if (statuses == null || statuses.isEmpty()) {
            return 0;
        }
        Long count = selectCount(new LambdaQueryWrapperX<EnrollmentDO>()
                .in(EnrollmentDO::getEnrollmentStatus, statuses));
        return count != null ? count.intValue() : 0;
    }

    default PageResult<EnrollmentDO> selectPage(EnrollmentPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<EnrollmentDO>()
                .eqIfPresent(EnrollmentDO::getEnrollmentNo, reqVO.getEnrollmentNo())
                .eqIfPresent(EnrollmentDO::getMemberId, reqVO.getMemberId())
                .eqIfPresent(EnrollmentDO::getSessionId, reqVO.getSessionId())
                .eqIfPresent(EnrollmentDO::getGrouponRecordId, reqVO.getGrouponRecordId())
                .likeIfPresent(EnrollmentDO::getRealName, reqVO.getRealName())
                .eqIfPresent(EnrollmentDO::getPhone, reqVO.getPhone())
                .eqIfPresent(EnrollmentDO::getEnrollmentStatus, reqVO.getEnrollmentStatus())
                .betweenIfPresent(EnrollmentDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(EnrollmentDO::getId));
    }

    /** 按加密后的身份证 + 班期ID 查（用于重复报名检查） */
    default EnrollmentDO selectByIdCardAndSession(String encryptedIdCard, Long sessionId) {
        return selectOne(new LambdaQueryWrapperX<EnrollmentDO>()
                .eq(EnrollmentDO::getIdCard, encryptedIdCard)
                .eq(EnrollmentDO::getSessionId, sessionId)
                .ne(EnrollmentDO::getEnrollmentStatus, "CANCELLED"));
    }

    /** 锁定报名行（尾款优惠/过期等金额变更场景使用，防止并发改乱） */
    default EnrollmentDO selectByIdForUpdate(Long id) {
        return selectOne(new LambdaQueryWrapperX<EnrollmentDO>()
                .eq(EnrollmentDO::getId, id)
                .last("FOR UPDATE"));
    }

    /** 查某学员的所有报名，按创建时间倒序 */
    default List<EnrollmentDO> selectListByMemberId(Long memberId) {
        return selectList(new LambdaQueryWrapperX<EnrollmentDO>()
                .eq(EnrollmentDO::getMemberId, memberId)
                .orderByDesc(EnrollmentDO::getCreateTime));
    }

    /** 绑定拼团记录ID */
    @Update("UPDATE maritime_enrollment SET groupon_record_id = #{grouponRecordId} WHERE id = #{id} AND deleted = 0")
    int updateGrouponRecordId(@Param("id") Long id, @Param("grouponRecordId") Long grouponRecordId);

    /** 更新报名状态（幂等，CAS 由调用方保证） */
    @Update("UPDATE maritime_enrollment SET enrollment_status = #{newStatus} WHERE id = #{id} AND deleted = 0")
    int updateStatus(@Param("id") Long id, @Param("newStatus") String newStatus);

    /**
     * 取消待支付报名：CAS 只允许 PENDING_DEPOSIT → CANCELLED，
     * 避免与支付回调并发时把已支付的报名覆盖成取消。
     */
    @Update("UPDATE maritime_enrollment SET enrollment_status = 'CANCELLED', cancel_reason = #{reason} " +
            "WHERE id = #{id} AND enrollment_status = 'PENDING_DEPOSIT' AND deleted = 0")
    int cancelPendingEnrollment(@Param("id") Long id, @Param("reason") String reason);

    /**
     * 支付成功后原子累加已付金额并推进状态；已取消的报名不再复活。
     *
     * @return 0 表示报名已取消或不存在，调用方需转人工退款
     */
    @Update("UPDATE maritime_enrollment SET enrollment_status = #{newStatus}, " +
            "paid_amount = paid_amount + #{amount} " +
            "WHERE id = #{id} AND deleted = 0 AND enrollment_status <> 'CANCELLED'")
    int updateStatusAndAddPaidAmount(@Param("id") Long id, @Param("newStatus") String newStatus,
                                     @Param("amount") BigDecimal amount);

    /**
     * 尾款支付成功：原子累加已付金额、推进状态并清零尾款；已取消的报名不再复活。
     */
    @Update("UPDATE maritime_enrollment SET enrollment_status = #{newStatus}, " +
            "paid_amount = paid_amount + #{amount}, balance_amount = 0 " +
            "WHERE id = #{id} AND deleted = 0 AND enrollment_status <> 'CANCELLED'")
    int updateStatusAndAddPaidAmountAndClearBalance(@Param("id") Long id, @Param("newStatus") String newStatus,
                                                    @Param("amount") BigDecimal amount);

    /** 查询 DEPOSITED 状态且班期开始日期在指定日期之前的报名（尾款催缴用） */
    default List<EnrollmentDO> selectDepositedWithBalanceDueBefore(LocalDate dueDate) {
        return selectList(new LambdaQueryWrapperX<EnrollmentDO>()
                .eq(EnrollmentDO::getEnrollmentStatus, "DEPOSITED")
                .le(EnrollmentDO::getBalanceDueDate, dueDate));
    }

    /** 按状态查询报名（结班任务等使用） */
    default List<EnrollmentDO> selectListByStatus(String status) {
        return selectList(new LambdaQueryWrapperX<EnrollmentDO>()
                .eq(EnrollmentDO::getEnrollmentStatus, status));
    }

    /** 统计指定时间段内的新报名数（Dashboard 用） */
    @Select("SELECT COUNT(*) FROM maritime_enrollment WHERE create_time >= #{start} AND create_time <= #{end} AND deleted = 0")
    int countByCreateTimeBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /** 统计指定班期的指定状态报名数（Dashboard SessionProgress 用，单班期） */
    @Select("SELECT COUNT(*) FROM maritime_enrollment WHERE session_id = #{sessionId} AND enrollment_status = #{status} AND deleted = 0")
    int countBySessionIdAndStatus(@Param("sessionId") Long sessionId, @Param("status") String status);

    /** 批量统计多班期的已完成报名数（Dashboard SessionProgress 批量用，避免 N+1） */
    @Select("<script>SELECT session_id AS sessionId, COUNT(*) AS cnt " +
            "FROM maritime_enrollment WHERE session_id IN " +
            "<foreach collection='sessionIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> " +
            "AND enrollment_status = 'COMPLETED' AND deleted = 0 " +
            "GROUP BY session_id</script>")
    List<Map<String, Object>> countCompletedGroupBySessionIds(@Param("sessionIds") List<Long> sessionIds);

    /** 查询近 N 天每日报名数（趋势图用），返回 Map 列表，key: stat_date, value: cnt */
    @Select("SELECT DATE(create_time) AS stat_date, COUNT(*) AS cnt " +
            "FROM maritime_enrollment WHERE create_time >= #{since} AND deleted = 0 " +
            "GROUP BY DATE(create_time) ORDER BY stat_date ASC")
    List<Map<String, Object>> selectDailyEnrollmentCounts(@Param("since") LocalDateTime since);

    /** 查某班期全部有效报名（导出用，排除已取消），LIMIT 10001 防止全表扫描 */
    default List<EnrollmentDO> selectListBySessionIdForExport(Long sessionId) {
        return selectList(new LambdaQueryWrapperX<EnrollmentDO>()
                .eq(EnrollmentDO::getSessionId, sessionId)
                .ne(EnrollmentDO::getEnrollmentStatus, "CANCELLED")
                .orderByAsc(EnrollmentDO::getId)
                .last("LIMIT 10001"));
    }

}