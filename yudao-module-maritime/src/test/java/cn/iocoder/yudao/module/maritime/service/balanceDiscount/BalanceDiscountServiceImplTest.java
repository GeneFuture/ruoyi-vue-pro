package cn.iocoder.yudao.module.maritime.service.balanceDiscount;

import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.maritime.controller.admin.balanceDiscount.vo.BalanceDiscountApplyReqVO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.balanceDiscount.BalanceDiscountDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.enrollment.EnrollmentDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.enrollmentOrder.EnrollmentOrderDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.session.CourseSessionDO;
import cn.iocoder.yudao.module.maritime.dal.mysql.balanceDiscount.BalanceDiscountMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.enrollment.EnrollmentMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.enrollmentOrder.EnrollmentOrderMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.session.CourseSessionMapper;
import cn.iocoder.yudao.module.maritime.service.manualTask.ManualTaskService;
import cn.iocoder.yudao.module.maritime.service.notify.MaritimeNotifyService;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.randomLongId;
import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link BalanceDiscountServiceImpl} 的单元测试
 *
 * 覆盖：尾款优惠（含优惠到 0 结清）、优惠过期恢复尾款、尾款支付后结算。
 */
@Import(BalanceDiscountServiceImpl.class)
public class BalanceDiscountServiceImplTest extends BaseDbUnitTest {

    @Resource
    private BalanceDiscountServiceImpl balanceDiscountService;
    @Resource
    private BalanceDiscountMapper balanceDiscountMapper;
    @Resource
    private EnrollmentMapper enrollmentMapper;
    @Resource
    private EnrollmentOrderMapper enrollmentOrderMapper;
    @Resource
    private CourseSessionMapper courseSessionMapper;

    @MockitoBean
    private ManualTaskService manualTaskService;
    @MockitoBean
    private MaritimeNotifyService maritimeNotifyService;

    private CourseSessionDO insertSession() {
        CourseSessionDO session = CourseSessionDO.builder()
                .courseId(randomLongId()).sessionCode("SC-" + randomLongId()).sessionName("测试班期")
                .durationDays(5).startDate(LocalDate.now().plusDays(30)).endDate(LocalDate.now().plusDays(35))
                .maxStudents(30).enrolledCount(1).sessionStatus("OPEN").build();
        courseSessionMapper.insert(session);
        return session;
    }

    private EnrollmentDO insertDepositedEnrollment(Long sessionId, BigDecimal balance) {
        EnrollmentDO enrollment = EnrollmentDO.builder()
                .enrollmentNo("EN-" + randomLongId()).memberId(randomLongId()).sessionId(sessionId)
                .realName("张三").idCard("110101199002022345").phone("13900139000")
                .totalAmount(balance.add(new BigDecimal("500.00")))
                .depositAmountSnapshot(new BigDecimal("500.00"))
                .balanceAmount(balance).balanceDiscountAmount(BigDecimal.ZERO)
                .paidAmount(new BigDecimal("500.00")).enrollmentStatus("DEPOSITED").build();
        enrollmentMapper.insert(enrollment);
        return enrollment;
    }

    private void insertPaidDeposit(Long enrollmentId) {
        enrollmentOrderMapper.insert(EnrollmentOrderDO.builder()
                .enrollmentId(enrollmentId).orderNo("OD-" + randomLongId()).orderType("DEPOSIT")
                .amount(new BigDecimal("500.00")).orderStatus("PAID")
                .expireTime(LocalDateTime.now().plusMinutes(30)).build());
    }

    private BalanceDiscountApplyReqVO buildReq(Long enrollmentId, String amount) {
        BalanceDiscountApplyReqVO reqVO = new BalanceDiscountApplyReqVO();
        reqVO.setEnrollmentId(enrollmentId);
        reqVO.setDiscountAmount(new BigDecimal(amount));
        reqVO.setReason("老学员回馈");
        reqVO.setExpireTime(LocalDateTime.now().plusHours(48));
        return reqVO;
    }

    @Test
    public void testApplyDiscount_success() {
        CourseSessionDO session = insertSession();
        EnrollmentDO enrollment = insertDepositedEnrollment(session.getId(), new BigDecimal("1000.00"));
        insertPaidDeposit(enrollment.getId());

        Long recordId = balanceDiscountService.applyDiscount(buildReq(enrollment.getId(), "100.00"), 9L);

        EnrollmentDO updated = enrollmentMapper.selectById(enrollment.getId());
        assertEquals(0, new BigDecimal("900.00").compareTo(updated.getBalanceAmount()));
        assertEquals(0, new BigDecimal("100.00").compareTo(updated.getBalanceDiscountAmount()));
        assertEquals("DEPOSITED", updated.getEnrollmentStatus());
        BalanceDiscountDO record = balanceDiscountMapper.selectById(recordId);
        assertEquals("ACTIVE", record.getStatus());
        assertEquals(9L, record.getOperatorId());
        assertNotNull(record.getExpireTime());
    }

    @Test
    public void testApplyDiscount_zeroBalanceSettled() {
        CourseSessionDO session = insertSession();
        EnrollmentDO enrollment = insertDepositedEnrollment(session.getId(), new BigDecimal("100.00"));
        insertPaidDeposit(enrollment.getId());

        Long recordId = balanceDiscountService.applyDiscount(buildReq(enrollment.getId(), "100.00"), 9L);

        EnrollmentDO updated = enrollmentMapper.selectById(enrollment.getId());
        assertEquals(0, BigDecimal.ZERO.compareTo(updated.getBalanceAmount()));
        // 优惠到 0 自动视为已付清
        assertEquals("PAID_OFF", updated.getEnrollmentStatus());
        BalanceDiscountDO record = balanceDiscountMapper.selectById(recordId);
        assertEquals("SETTLED", record.getStatus());
        assertNull(record.getExpireTime());
    }

    @Test
    public void testExpireDiscount_restoreBalance() {
        CourseSessionDO session = insertSession();
        EnrollmentDO enrollment = insertDepositedEnrollment(session.getId(), new BigDecimal("900.00"));
        insertPaidDeposit(enrollment.getId());
        enrollmentMapper.updateById(EnrollmentDO.builder().id(enrollment.getId())
                .balanceDiscountAmount(new BigDecimal("100.00")).build());
        BalanceDiscountDO record = BalanceDiscountDO.builder()
                .enrollmentId(enrollment.getId()).discountAmount(new BigDecimal("100.00"))
                .reason("测试优惠").operatorId(9L)
                .expireTime(LocalDateTime.now().minusMinutes(1)).status("ACTIVE").build();
        balanceDiscountMapper.insert(record);

        int count = balanceDiscountService.expireDiscounts();

        assertEquals(1, count);
        EnrollmentDO updated = enrollmentMapper.selectById(enrollment.getId());
        assertEquals(0, new BigDecimal("1000.00").compareTo(updated.getBalanceAmount()));
        assertEquals(0, BigDecimal.ZERO.compareTo(updated.getBalanceDiscountAmount()));
        assertEquals("EXPIRED", balanceDiscountMapper.selectById(record.getId()).getStatus());
    }

    @Test
    public void testSettleByEnrollmentId() {
        CourseSessionDO session = insertSession();
        EnrollmentDO enrollment = insertDepositedEnrollment(session.getId(), new BigDecimal("900.00"));
        BalanceDiscountDO record = BalanceDiscountDO.builder()
                .enrollmentId(enrollment.getId()).discountAmount(new BigDecimal("100.00"))
                .reason("测试优惠").operatorId(9L).status("ACTIVE").build();
        balanceDiscountMapper.insert(record);

        balanceDiscountService.settleByEnrollmentId(enrollment.getId());

        assertEquals("SETTLED", balanceDiscountMapper.selectById(record.getId()).getStatus());
    }

}
