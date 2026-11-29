package cn.iocoder.yudao.module.maritime.service.refundApply;

import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.maritime.dal.dataobject.enrollment.EnrollmentDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.enrollmentOrder.EnrollmentOrderDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.refundApply.RefundApplyDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.session.CourseSessionDO;
import cn.iocoder.yudao.module.maritime.dal.mysql.enrollment.EnrollmentMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.enrollmentOrder.EnrollmentOrderMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.refundApply.RefundApplyMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.session.CourseSessionMapper;
import cn.iocoder.yudao.module.maritime.service.groupon.GrouponService;
import cn.iocoder.yudao.module.maritime.service.manualTask.ManualTaskService;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

/**
 * {@link RefundApplyServiceImpl} 的单元测试类
 *
 * 重点覆盖：合格证更新全款报名的人工退款登记后，退费申请 / 支付订单 / 报名状态 / 班期名额是否正确联动。
 */
@Import(RefundApplyServiceImpl.class)
public class RefundApplyServiceImplTest extends BaseDbUnitTest {

    @Resource
    private RefundApplyServiceImpl refundApplyService;
    @Resource
    private RefundApplyMapper refundApplyMapper;
    @Resource
    private EnrollmentMapper enrollmentMapper;
    @Resource
    private EnrollmentOrderMapper enrollmentOrderMapper;
    @Resource
    private CourseSessionMapper courseSessionMapper;

    @MockitoBean
    private GrouponService grouponService;
    @MockitoBean
    private ManualTaskService manualTaskService;

    @Test
    public void testApproveRefund_certUpdateFullPayment_success() {
        // 1. 合格证更新月班：course_id = 0，全款报名已支付
        CourseSessionDO session = CourseSessionDO.builder()
                .courseId(0L).sessionType("CERT_UPDATE").sessionCode("CU-TEST-001")
                .sessionName("测试合格证更新月班").durationDays(30)
                .startDate(LocalDate.now()).endDate(LocalDate.now().plusDays(30))
                .maxStudents(30).enrolledCount(1).sessionStatus("OPEN").build();
        courseSessionMapper.insert(session);

        EnrollmentDO enrollment = EnrollmentDO.builder()
                .enrollmentNo("EN-TEST-REFUND-001").memberId(300L).sessionId(session.getId())
                .realName("测试学员").idCard("110101199002022345").phone("13900139000")
                .totalAmount(new BigDecimal("800.00")).depositAmountSnapshot(BigDecimal.ZERO)
                .balanceAmount(BigDecimal.ZERO).paidAmount(new BigDecimal("800.00"))
                .enrollmentStatus("MANUAL_PROCESSING").build();
        enrollmentMapper.insert(enrollment);

        EnrollmentOrderDO order = EnrollmentOrderDO.builder()
                .enrollmentId(enrollment.getId()).orderNo("OD-TEST-REFUND-001").orderType("FULL")
                .amount(new BigDecimal("800.00")).orderStatus("PAID")
                .expireTime(LocalDateTime.now().plusMinutes(30)).build();
        enrollmentOrderMapper.insert(order);

        RefundApplyDO apply = RefundApplyDO.builder()
                .enrollmentId(enrollment.getId()).orderId(order.getId()).memberId(300L)
                .applyReason("测试退费").applyStatus("PENDING").build();
        refundApplyMapper.insert(apply);

        // 2. 后台登记退款结果
        refundApplyService.approveRefund(apply.getId(), new BigDecimal("800.00"), 1L, "同意退款");

        // 3. 校验整条链路
        RefundApplyDO savedApply = refundApplyMapper.selectById(apply.getId());
        assertEquals("REFUNDED", savedApply.getApplyStatus());
        assertEquals(0, new BigDecimal("800.00").compareTo(savedApply.getRefundAmount()));
        assertEquals(1L, savedApply.getApproverId());
        assertEquals("REFUNDED", enrollmentOrderMapper.selectById(order.getId()).getOrderStatus());
        assertEquals("CANCELLED", enrollmentMapper.selectById(enrollment.getId()).getEnrollmentStatus());
        assertEquals(0, courseSessionMapper.selectById(session.getId()).getEnrolledCount());
        verify(manualTaskService).closeAllOpenTasks(eq(enrollment.getId()), anyString(), eq(1L));
    }

}
