package cn.iocoder.yudao.module.maritime.service.enrollment;

import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.maritime.controller.app.enrollment.vo.AppEnrollmentCreateReqVO;
import cn.iocoder.yudao.module.maritime.controller.app.enrollment.vo.AppEnrollmentCreateRespVO;
import cn.iocoder.yudao.module.maritime.controller.app.enrollment.vo.AppEnrollmentListRespVO;
import cn.iocoder.yudao.module.maritime.controller.app.enrollment.vo.AppRefundApplyReqVO;
import cn.iocoder.yudao.module.maritime.controller.app.order.vo.AppPayOrderRespVO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.enrollment.EnrollmentDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.enrollmentOrder.EnrollmentOrderDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.fee.OptionalFeeDateOption;
import cn.iocoder.yudao.module.maritime.dal.dataobject.fee.OptionalFeeItem;
import cn.iocoder.yudao.module.maritime.dal.dataobject.refundApply.RefundApplyDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.session.CourseSessionDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.sessionFeeConfig.SessionFeeConfigDO;
import cn.iocoder.yudao.module.maritime.dal.mysql.enrollment.EnrollmentMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.enrollmentOrder.EnrollmentOrderMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.refundApply.RefundApplyMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.session.CourseSessionMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.sessionFeeConfig.SessionFeeConfigMapper;
import cn.iocoder.yudao.module.maritime.enums.ManualTaskTypeEnum;
import cn.iocoder.yudao.module.maritime.mq.event.DepositPaidEvent;
import cn.iocoder.yudao.module.maritime.mq.event.EnrollmentCreatedEvent;
import cn.iocoder.yudao.module.maritime.service.balanceDiscount.BalanceDiscountService;
import cn.iocoder.yudao.module.maritime.service.groupon.GrouponService;
import cn.iocoder.yudao.module.maritime.service.manualTask.ManualTaskService;
import cn.iocoder.yudao.module.maritime.service.refundApply.RefundApplyService;
import cn.iocoder.yudao.module.maritime.service.studentInfo.StudentInfoService;
import cn.iocoder.yudao.module.pay.api.order.PayOrderApi;
import cn.iocoder.yudao.module.pay.api.order.dto.PayOrderRespDTO;
import cn.iocoder.yudao.module.pay.enums.order.PayOrderStatusEnum;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.randomLongId;
import static cn.iocoder.yudao.module.maritime.enums.ErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * {@link EnrollmentServiceImpl} 的单元测试类
 *
 * 重点覆盖：定金支付幂等（CAS）、超卖防护、报名重复校验、T09 事件发布时机
 *
 * 注：ApplicationEventPublisher 不能用 {@code @MockitoBean} 模拟——Spring 容器把
 * ApplicationContext 自身注册为该类型的 resolvableDependency，按类型自动装配时会优先于普通 Mock Bean
 * 注入到被测 Service，导致 verify() 永远收不到调用。改用官方推荐的 {@code @RecordApplicationEvents}
 * + {@link ApplicationEvents} 来断言事件是否被发布。
 */
@Import(EnrollmentServiceImpl.class)
@RecordApplicationEvents
public class EnrollmentServiceImplTest extends BaseDbUnitTest {

    @Resource
    private EnrollmentServiceImpl enrollmentService;
    @Resource
    private EnrollmentMapper enrollmentMapper;
    @Resource
    private EnrollmentOrderMapper enrollmentOrderMapper;
    @Resource
    private CourseSessionMapper courseSessionMapper;
    @Resource
    private SessionFeeConfigMapper sessionFeeConfigMapper;
    @Resource
    private RefundApplyMapper refundApplyMapper;
    @Autowired
    private ApplicationEvents events;

    @MockitoBean
    private PayOrderApi payOrderApi;
    @MockitoBean
    private GrouponService grouponService;
    @MockitoBean
    private RefundApplyService refundApplyService;
    @MockitoBean
    private BalanceDiscountService balanceDiscountService;
    @MockitoBean
    private ManualTaskService manualTaskService;
    @MockitoBean
    private StudentInfoService studentInfoService;

    private CourseSessionDO insertOpenSession(int maxStudents, int enrolledCount) {
        CourseSessionDO session = CourseSessionDO.builder()
                .courseId(randomLongId())
                .sessionCode("SC-" + randomLongId())
                .durationDays(5)
                .startDate(LocalDate.now().plusDays(30))
                .endDate(LocalDate.now().plusDays(35))
                .maxStudents(maxStudents)
                .enrolledCount(enrolledCount)
                .sessionStatus("OPEN")
                .build();
        courseSessionMapper.insert(session);
        return session;
    }

    private SessionFeeConfigDO insertFeeConfig(Long sessionId, BigDecimal tuition, BigDecimal deposit) {
        SessionFeeConfigDO feeConfig = SessionFeeConfigDO.builder()
                .sessionId(sessionId)
                .tuitionAmount(tuition)
                .depositAmount(deposit)
                .isGrouponEnabled(false)
                .grouponDiscountAmount(BigDecimal.ZERO)
                .grouponRequiredCount(3)
                .grouponExpireHours(24)
                .grouponFailDiscountAmount(BigDecimal.ZERO)
                .isDepositRefundable(true)
                .balanceDueDaysBeforeStart(7)
                .build();
        sessionFeeConfigMapper.insert(feeConfig);
        return feeConfig;
    }

    private AppEnrollmentCreateReqVO buildCreateReqVO(Long sessionId) {
        AppEnrollmentCreateReqVO reqVO = new AppEnrollmentCreateReqVO();
        reqVO.setSessionId(sessionId);
        reqVO.setRealName("张三");
        reqVO.setIdCard("110101199001011234");
        reqVO.setPhone("13800138000");
        reqVO.setJoinGroupon(false);
        return reqVO;
    }

    private CourseSessionDO insertCertUpdateSession(int maxStudents, int enrolledCount) {
        CourseSessionDO session = CourseSessionDO.builder()
                .courseId(0L)
                .sessionType("CERT_UPDATE")
                .sessionCode("CU-" + randomLongId())
                .sessionName("2026年11-12月合格证更新")
                .durationDays(31)
                .startDate(LocalDate.now().plusDays(1))
                .endDate(LocalDate.now().plusDays(31))
                .maxStudents(maxStudents)
                .enrolledCount(enrolledCount)
                .sessionStatus("OPEN")
                .build();
        courseSessionMapper.insert(session);
        return session;
    }

    private SessionFeeConfigDO insertCertUpdateFeeConfig(Long sessionId, LocalDate z01Date, LocalDate z02Date) {
        SessionFeeConfigDO feeConfig = SessionFeeConfigDO.builder()
                .sessionId(sessionId)
                .tuitionAmount(BigDecimal.ZERO)
                .depositAmount(BigDecimal.ZERO)
                .isGrouponEnabled(false)
                .grouponDiscountAmount(BigDecimal.ZERO)
                .grouponRequiredCount(3)
                .grouponExpireHours(24)
                .grouponFailDiscountAmount(BigDecimal.ZERO)
                .isDepositRefundable(false)
                .balanceDueDaysBeforeStart(0)
                .optionalFeeItems(List.of(
                        OptionalFeeItem.builder().code("Z01").name("基本安全更新")
                                .amount(new BigDecimal("400.00")).enabled(true)
                                .dateOptions(List.of(new OptionalFeeDateOption(z01Date.toString(), "AM", "OPEN")))
                                .build(),
                        OptionalFeeItem.builder().code("Z02").name("精通艇筏更新")
                                .amount(new BigDecimal("200.00")).enabled(true)
                                .dateOptions(List.of(new OptionalFeeDateOption(z02Date.toString(), "AM", "OPEN")))
                                .build()))
                .build();
        sessionFeeConfigMapper.insert(feeConfig);
        return feeConfig;
    }

    /** Z01 两天课程：周四+周五，全天，日期成对选择 */
    private SessionFeeConfigDO insertCertUpdatePairFeeConfig(Long sessionId, LocalDate start, LocalDate end) {
        SessionFeeConfigDO feeConfig = SessionFeeConfigDO.builder()
                .sessionId(sessionId)
                .tuitionAmount(BigDecimal.ZERO)
                .depositAmount(BigDecimal.ZERO)
                .isGrouponEnabled(false)
                .grouponDiscountAmount(BigDecimal.ZERO)
                .grouponRequiredCount(3)
                .grouponExpireHours(24)
                .grouponFailDiscountAmount(BigDecimal.ZERO)
                .isDepositRefundable(false)
                .balanceDueDaysBeforeStart(0)
                .optionalFeeItems(List.of(OptionalFeeItem.builder().code("Z01").name("基本安全更新")
                        .amount(new BigDecimal("400.00")).enabled(true)
                        .dateOptions(List.of(
                                new OptionalFeeDateOption(start.toString(), "ALL", "OPEN"),
                                new OptionalFeeDateOption(end.toString(), "ALL", "OPEN")))
                        .build()))
                .build();
        sessionFeeConfigMapper.insert(feeConfig);
        return feeConfig;
    }

    private AppEnrollmentCreateReqVO.SelectedFee selectedFee(String code, LocalDate date, String period) {
        AppEnrollmentCreateReqVO.SelectedFee fee = new AppEnrollmentCreateReqVO.SelectedFee();
        fee.setCode(code);
        fee.setDate(date);
        fee.setPeriod(period);
        return fee;
    }

    @Test
    public void testCreateEnrollmentForApp_success() {
        CourseSessionDO session = insertOpenSession(30, 5);
        insertFeeConfig(session.getId(), new BigDecimal("5000.00"), new BigDecimal("1000.00"));
        Long memberId = randomLongId();

        AppEnrollmentCreateRespVO respVO = enrollmentService.createEnrollmentForApp(buildCreateReqVO(session.getId()), memberId);

        assertNotNull(respVO.getEnrollmentId());
        assertNotNull(respVO.getOrderId());
        assertEquals(new BigDecimal("1000.00"), respVO.getDepositAmount());

        EnrollmentDO enrollment = enrollmentMapper.selectById(respVO.getEnrollmentId());
        assertEquals("PENDING_DEPOSIT", enrollment.getEnrollmentStatus());
        assertEquals(memberId, enrollment.getMemberId());

        EnrollmentOrderDO order = enrollmentOrderMapper.selectById(respVO.getOrderId());
        assertEquals("DEPOSIT", order.getOrderType());
        assertEquals("PENDING", order.getOrderStatus());
        assertEquals(new BigDecimal("1000.00"), order.getAmount());

        // 名额 CAS 自增
        CourseSessionDO updatedSession = courseSessionMapper.selectById(session.getId());
        assertEquals(6, updatedSession.getEnrolledCount());

        // T09: 报名创建事件已发布
        assertEquals(1, events.stream(EnrollmentCreatedEvent.class).count());
    }

    @Test
    public void testCreateEnrollmentForApp_certUpdate_success() {
        CourseSessionDO session = insertCertUpdateSession(30, 0);
        LocalDate z01Date = LocalDate.now().plusDays(1);
        LocalDate z02Date = LocalDate.now().plusDays(2);
        insertCertUpdateFeeConfig(session.getId(), z01Date, z02Date);
        AppEnrollmentCreateReqVO reqVO = buildCreateReqVO(session.getId());
        reqVO.setSelectedFees(List.of(
                selectedFee("Z01", z01Date, "AM"),
                selectedFee("Z02", z02Date, "AM")));

        AppEnrollmentCreateRespVO respVO = enrollmentService.createEnrollmentForApp(reqVO, randomLongId());

        assertNotNull(respVO.getEnrollmentId());
        assertEquals(0, new BigDecimal("600").compareTo(respVO.getDepositAmount()));

        EnrollmentDO enrollment = enrollmentMapper.selectById(respVO.getEnrollmentId());
        assertEquals(0, new BigDecimal("600").compareTo(enrollment.getTotalAmount()));
        assertEquals(0, BigDecimal.ZERO.compareTo(enrollment.getDepositAmountSnapshot()));
        assertEquals(0, BigDecimal.ZERO.compareTo(enrollment.getBalanceAmount()));
        assertEquals(2, enrollment.getSelectedOptionalFees().size());

        EnrollmentOrderDO order = enrollmentOrderMapper.selectById(respVO.getOrderId());
        assertEquals("FULL", order.getOrderType());
        assertEquals(0, new BigDecimal("600").compareTo(order.getAmount()));

        CourseSessionDO updatedSession = courseSessionMapper.selectById(session.getId());
        assertEquals(1, updatedSession.getEnrolledCount());
        assertEquals(1, events.stream(EnrollmentCreatedEvent.class).count());
    }

    @Test
    public void testHandleDepositPaid_certUpdate_twoCourses() {
        // 2 门课程合计 600 元，只生成一张 FULL 订单
        CourseSessionDO session = insertCertUpdateSession(30, 0);
        LocalDate z01Date = LocalDate.now().plusDays(1);
        LocalDate z02Date = LocalDate.now().plusDays(2);
        insertCertUpdateFeeConfig(session.getId(), z01Date, z02Date);
        AppEnrollmentCreateReqVO reqVO = buildCreateReqVO(session.getId());
        reqVO.setSelectedFees(List.of(
                selectedFee("Z01", z01Date, "AM"),
                selectedFee("Z02", z02Date, "AM")));
        AppEnrollmentCreateRespVO respVO = enrollmentService.createEnrollmentForApp(reqVO, randomLongId());

        EnrollmentOrderDO order = enrollmentOrderMapper.selectById(respVO.getOrderId());
        when(payOrderApi.getOrder(any()))
                .thenReturn(buildSuccessPayOrder(order.getOrderNo(), 60000)); // 600.00 元

        enrollmentService.handleDepositPaid(order.getOrderNo(), 666L);

        // 订单、报名状态都应正确推进，已付金额为两门课程合计
        EnrollmentOrderDO updatedOrder = enrollmentOrderMapper.selectById(order.getId());
        assertEquals("PAID", updatedOrder.getOrderStatus());
        assertNotNull(updatedOrder.getPayTime());

        EnrollmentDO updatedEnrollment = enrollmentMapper.selectById(respVO.getEnrollmentId());
        assertEquals("PAID_OFF", updatedEnrollment.getEnrollmentStatus());
        assertEquals(0, new BigDecimal("600.00").compareTo(updatedEnrollment.getPaidAmount()));
        assertEquals(2, updatedEnrollment.getSelectedOptionalFees().size());
    }

    @Test
    public void testCreateEnrollmentForApp_certUpdate_twoDayPair() {
        CourseSessionDO session = insertCertUpdateSession(30, 0);
        LocalDate thursday = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.THURSDAY));
        LocalDate friday = thursday.plusDays(1);
        insertCertUpdatePairFeeConfig(session.getId(), thursday, friday);
        AppEnrollmentCreateReqVO reqVO = buildCreateReqVO(session.getId());
        AppEnrollmentCreateReqVO.SelectedFee fee = selectedFee("Z01", thursday, "ALL");
        fee.setEndDate(friday);
        reqVO.setSelectedFees(List.of(fee));

        AppEnrollmentCreateRespVO respVO = enrollmentService.createEnrollmentForApp(reqVO, randomLongId());

        EnrollmentDO enrollment = enrollmentMapper.selectById(respVO.getEnrollmentId());
        assertEquals(1, enrollment.getSelectedOptionalFees().size());
        assertEquals(thursday.toString(), enrollment.getSelectedOptionalFees().get(0).getDate());
        assertEquals(friday.toString(), enrollment.getSelectedOptionalFees().get(0).getEndDate());
        assertEquals("ALL", enrollment.getSelectedOptionalFees().get(0).getPeriod());
        assertEquals(0, new BigDecimal("400").compareTo(enrollment.getTotalAmount()));
    }

    @Test
    public void testCreateEnrollmentForApp_certUpdate_twoDayPairNotConsecutive() {
        CourseSessionDO session = insertCertUpdateSession(30, 0);
        LocalDate thursday = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.THURSDAY));
        LocalDate friday = thursday.plusDays(1);
        insertCertUpdatePairFeeConfig(session.getId(), thursday, friday);
        AppEnrollmentCreateReqVO reqVO = buildCreateReqVO(session.getId());
        AppEnrollmentCreateReqVO.SelectedFee fee = selectedFee("Z01", thursday, "ALL");
        fee.setEndDate(thursday.plusDays(2));
        reqVO.setSelectedFees(List.of(fee));

        assertServiceException(() -> enrollmentService.createEnrollmentForApp(reqVO, randomLongId()),
                CERT_UPDATE_ITEM_INVALID);
    }

    @Test
    public void testCreateEnrollmentForApp_sessionNotOpen() {
        CourseSessionDO session = insertOpenSession(30, 0);
        courseSessionMapper.updateById(CourseSessionDO.builder().id(session.getId()).sessionStatus("DRAFT").build());
        insertFeeConfig(session.getId(), new BigDecimal("5000"), new BigDecimal("1000"));

        assertServiceException(() -> enrollmentService.createEnrollmentForApp(buildCreateReqVO(session.getId()), randomLongId()),
                SESSION_NOT_OPEN);
    }

    @Test
    public void testCreateEnrollmentForApp_sessionFull() {
        CourseSessionDO session = insertOpenSession(10, 10); // 已满
        insertFeeConfig(session.getId(), new BigDecimal("5000"), new BigDecimal("1000"));

        assertServiceException(() -> enrollmentService.createEnrollmentForApp(buildCreateReqVO(session.getId()), randomLongId()),
                SESSION_FULL);
        // 名额已满时不应再次写入
        assertEquals(0, events.stream(EnrollmentCreatedEvent.class).count());
    }

    @Test
    public void testCreateEnrollmentForApp_feeConfigMissing() {
        CourseSessionDO session = insertOpenSession(30, 0);
        // 不插入费用配置

        assertServiceException(() -> enrollmentService.createEnrollmentForApp(buildCreateReqVO(session.getId()), randomLongId()),
                SESSION_FEE_CONFIG_NOT_EXISTS);
    }

    @Test
    public void testCreateEnrollmentForApp_duplicateIdCard() {
        CourseSessionDO session = insertOpenSession(30, 0);
        insertFeeConfig(session.getId(), new BigDecimal("5000"), new BigDecimal("1000"));
        AppEnrollmentCreateReqVO reqVO = buildCreateReqVO(session.getId());

        // 第一次报名成功
        enrollmentService.createEnrollmentForApp(reqVO, randomLongId());

        // 同一身份证 + 同一班期再次报名，应被拒绝
        assertServiceException(() -> enrollmentService.createEnrollmentForApp(reqVO, randomLongId()),
                ENROLLMENT_DUPLICATE);
    }

    @Test
    public void testGetMyEnrollments_refundProgress() {
        CourseSessionDO session = insertOpenSession(30, 0);
        Long memberId = randomLongId();
        EnrollmentDO enrollment = insertEnrollment(session.getId(), new BigDecimal("800.00"),
                BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("800.00"), memberId);
        enrollmentMapper.updateById(EnrollmentDO.builder().id(enrollment.getId())
                .enrollmentStatus("CANCELLED").build());
        refundApplyMapper.insert(RefundApplyDO.builder()
                .enrollmentId(enrollment.getId()).orderId(randomLongId()).memberId(memberId)
                .applyReason("测试退费").applyStatus("REFUNDED")
                .refundAmount(new BigDecimal("800.00")).refundTime(LocalDateTime.now())
                .build());

        List<AppEnrollmentListRespVO> list = enrollmentService.getMyEnrollments(memberId);

        // 退款完成后报名已取消，列表仍要能展示退费进度和金额
        assertEquals(1, list.size());
        assertEquals("REFUNDED", list.get(0).getRefundApplyStatus());
        assertEquals(0, new BigDecimal("800.00").compareTo(list.get(0).getRefundAmount()));
        assertNotNull(list.get(0).getRefundTime());
    }

    private EnrollmentDO insertEnrollment(Long sessionId, BigDecimal totalAmount, BigDecimal depositSnapshot,
                                          BigDecimal balanceAmount, BigDecimal paidAmount, Long memberId) {
        EnrollmentDO enrollment = EnrollmentDO.builder()
                .enrollmentNo("EN" + randomLongId())
                .memberId(memberId)
                .sessionId(sessionId)
                .realName("李四")
                .idCard("110101199002022345")
                .phone("13900139000")
                .totalAmount(totalAmount)
                .depositAmountSnapshot(depositSnapshot)
                .balanceAmount(balanceAmount)
                .paidAmount(paidAmount)
                .enrollmentStatus("PENDING_DEPOSIT")
                .build();
        enrollmentMapper.insert(enrollment);
        return enrollment;
    }

    private EnrollmentOrderDO insertDepositOrder(Long enrollmentId, BigDecimal amount, String status) {
        return insertOrder(enrollmentId, "DEPOSIT", amount, status);
    }

    private EnrollmentOrderDO insertOrder(Long enrollmentId, String orderType, BigDecimal amount, String status) {
        EnrollmentOrderDO order = EnrollmentOrderDO.builder()
                .enrollmentId(enrollmentId)
                .orderNo("OD" + randomLongId())
                .orderType(orderType)
                .amount(amount)
                .orderStatus(status)
                .expireTime(LocalDateTime.now().plusMinutes(30))
                .build();
        enrollmentOrderMapper.insert(order);
        return order;
    }

    /** 构造支付成功的 pay 单响应，供回调校验使用 */
    private PayOrderRespDTO buildSuccessPayOrder(String merchantOrderId, int price) {
        PayOrderRespDTO payOrderResp = new PayOrderRespDTO();
        payOrderResp.setMerchantOrderId(merchantOrderId);
        payOrderResp.setStatus(PayOrderStatusEnum.SUCCESS.getStatus());
        payOrderResp.setPrice(price);
        return payOrderResp;
    }

    @Test
    public void testHandleDepositPaid_success_noBalance() {
        EnrollmentDO enrollment = insertEnrollment(randomLongId(), new BigDecimal("1000.00"), new BigDecimal("1000.00"),
                BigDecimal.ZERO, BigDecimal.ZERO, randomLongId());
        EnrollmentOrderDO order = insertDepositOrder(enrollment.getId(), new BigDecimal("1000.00"), "PENDING");

        PayOrderRespDTO payOrderResp = buildSuccessPayOrder(order.getOrderNo(), 100000); // 1000.00 元 = 100000 分
        when(payOrderApi.getOrder(eq(888L))).thenReturn(payOrderResp);

        enrollmentService.handleDepositPaid(order.getOrderNo(), 888L);

        EnrollmentOrderDO updatedOrder = enrollmentOrderMapper.selectById(order.getId());
        assertEquals("PAID", updatedOrder.getOrderStatus());
        assertNotNull(updatedOrder.getPayTime());

        EnrollmentDO updatedEnrollment = enrollmentMapper.selectById(enrollment.getId());
        assertEquals("DEPOSITED", updatedEnrollment.getEnrollmentStatus());
        assertEquals(new BigDecimal("1000.00"), updatedEnrollment.getPaidAmount());

        assertEquals(1, events.stream(DepositPaidEvent.class).count());
        verify(grouponService).handleMemberPaid(enrollment.getId());
    }

    @Test
    public void testHandleDepositPaid_withBalance() {
        EnrollmentDO enrollment = insertEnrollment(randomLongId(), new BigDecimal("5000.00"), new BigDecimal("1000.00"),
                new BigDecimal("4000.00"), BigDecimal.ZERO, randomLongId());
        EnrollmentOrderDO order = insertDepositOrder(enrollment.getId(), new BigDecimal("1000.00"), "PENDING");
        when(payOrderApi.getOrder(any())).thenReturn(buildSuccessPayOrder(order.getOrderNo(), 100000));

        enrollmentService.handleDepositPaid(order.getOrderNo(), 999L);

        assertEquals(1, events.stream(DepositPaidEvent.class).count());
    }

    @Test
    public void testHandleDepositPaid_idempotent_secondCallIsNoOp() {
        EnrollmentDO enrollment = insertEnrollment(randomLongId(), new BigDecimal("1000.00"), new BigDecimal("1000.00"),
                BigDecimal.ZERO, BigDecimal.ZERO, randomLongId());
        EnrollmentOrderDO order = insertDepositOrder(enrollment.getId(), new BigDecimal("1000.00"), "PENDING");
        when(payOrderApi.getOrder(any())).thenReturn(buildSuccessPayOrder(order.getOrderNo(), 100000));

        enrollmentService.handleDepositPaid(order.getOrderNo(), 1L);
        enrollmentService.handleDepositPaid(order.getOrderNo(), 1L); // 重复回调

        // CAS 幂等：事件只应发布一次，拼团只应处理一次
        assertEquals(1, events.stream(DepositPaidEvent.class).count());
        verify(grouponService, times(1)).handleMemberPaid(enrollment.getId());
    }

    @Test
    public void testHandleDepositPaid_amountMismatch_skipsProcessing() {
        EnrollmentDO enrollment = insertEnrollment(randomLongId(), new BigDecimal("1000.00"), new BigDecimal("1000.00"),
                BigDecimal.ZERO, BigDecimal.ZERO, randomLongId());
        EnrollmentOrderDO order = insertDepositOrder(enrollment.getId(), new BigDecimal("1000.00"), "PENDING");

        PayOrderRespDTO payOrderResp = buildSuccessPayOrder(order.getOrderNo(), 50000); // 实付 500 元，与应付 1000 元不符
        when(payOrderApi.getOrder(any())).thenReturn(payOrderResp);

        enrollmentService.handleDepositPaid(order.getOrderNo(), 2L);

        EnrollmentOrderDO updatedOrder = enrollmentOrderMapper.selectById(order.getId());
        assertEquals("PENDING", updatedOrder.getOrderStatus());
        assertEquals(0, events.stream(DepositPaidEvent.class).count());
    }

    @Test
    public void testPayDeposit_idempotent_secondCallDoesNotRecreatePayOrder() {
        EnrollmentDO enrollment = insertEnrollment(randomLongId(), new BigDecimal("1000.00"), new BigDecimal("1000.00"),
                BigDecimal.ZERO, BigDecimal.ZERO, 100L);
        EnrollmentOrderDO order = insertDepositOrder(enrollment.getId(), new BigDecimal("1000.00"), "PENDING");
        when(payOrderApi.createOrder(any())).thenReturn(12345L);

        AppPayOrderRespVO first = enrollmentService.payDeposit(order.getId(), 100L);
        AppPayOrderRespVO second = enrollmentService.payDeposit(order.getId(), 100L);

        assertEquals(12345L, first.getPayOrderId());
        assertEquals(12345L, second.getPayOrderId());
        verify(payOrderApi, times(1)).createOrder(any());
    }

    @Test
    public void testCancelEnrollmentForApp_success() {
        CourseSessionDO session = insertOpenSession(30, 5);
        EnrollmentDO enrollment = insertEnrollment(session.getId(), new BigDecimal("1000.00"), new BigDecimal("1000.00"),
                BigDecimal.ZERO, BigDecimal.ZERO, 200L);
        EnrollmentOrderDO order = insertDepositOrder(enrollment.getId(), new BigDecimal("1000.00"), "PENDING");

        enrollmentService.cancelEnrollmentForApp(enrollment.getId(), 200L);

        assertEquals("CANCELLED", enrollmentMapper.selectById(enrollment.getId()).getEnrollmentStatus());
        assertEquals("CLOSED", enrollmentOrderMapper.selectById(order.getId()).getOrderStatus());
        assertEquals(4, courseSessionMapper.selectById(session.getId()).getEnrolledCount());
    }

    @Test
    public void testCancelEnrollmentForApp_wrongStatus_throws() {
        EnrollmentDO enrollment = insertEnrollment(randomLongId(), new BigDecimal("1000.00"), new BigDecimal("1000.00"),
                BigDecimal.ZERO, BigDecimal.ZERO, 300L);
        enrollmentMapper.updateById(EnrollmentDO.builder().id(enrollment.getId()).enrollmentStatus("DEPOSITED").build());

        assertServiceException(() -> enrollmentService.cancelEnrollmentForApp(enrollment.getId(), 300L),
                ENROLLMENT_CANCEL_NOT_ALLOWED);
    }

    @Test
    public void testApplyRefund_fullPaymentOrder_success() {
        EnrollmentDO enrollment = insertEnrollment(randomLongId(), new BigDecimal("400.00"), BigDecimal.ZERO,
                BigDecimal.ZERO, new BigDecimal("400.00"), 400L);
        enrollmentMapper.updateById(EnrollmentDO.builder()
                .id(enrollment.getId()).enrollmentStatus("PAID_OFF").build());
        EnrollmentOrderDO fullOrder = insertOrder(enrollment.getId(), "FULL", new BigDecimal("400.00"), "PAID");

        AppRefundApplyReqVO reqVO = new AppRefundApplyReqVO();
        reqVO.setEnrollmentId(enrollment.getId());
        reqVO.setApplyReason("测试全款退费");

        enrollmentService.applyRefund(reqVO, 400L);

        // 全款报名没有定金/尾款订单，退费必须能定位到 FULL 订单
        RefundApplyDO apply = refundApplyMapper.selectActiveByEnrollmentId(enrollment.getId());
        assertNotNull(apply);
        assertEquals(fullOrder.getId(), apply.getOrderId());
        assertEquals("PENDING", apply.getApplyStatus());
        assertEquals("MANUAL_PROCESSING", enrollmentMapper.selectById(enrollment.getId()).getEnrollmentStatus());
        verify(manualTaskService).createTaskIfAbsent(eq(enrollment.getId()), eq(400L), eq(fullOrder.getId()),
                eq("REFUND"), eq(apply.getId()), eq(ManualTaskTypeEnum.REFUND_APPLY.getType()), any());
    }

}
