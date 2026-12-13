package cn.iocoder.yudao.module.maritime.service.certUpdate;

import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.maritime.controller.admin.certUpdate.vo.CertUpdateBatchSaveReqVO;
import cn.iocoder.yudao.module.maritime.controller.admin.certUpdate.vo.CertUpdateGeneratePreviewReqVO;
import cn.iocoder.yudao.module.maritime.controller.admin.certUpdate.vo.CertUpdateGeneratePreviewRespVO;
import cn.iocoder.yudao.module.maritime.controller.admin.certUpdate.vo.CertUpdateDateStatsRespVO;
import cn.iocoder.yudao.module.maritime.controller.admin.certUpdate.vo.CertUpdateVenueVO;
import cn.iocoder.yudao.module.maritime.controller.app.certUpdate.vo.AppCertUpdateSessionRespVO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.course.CourseDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.enrollment.EnrollmentDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.fee.OptionalFeeItem;
import cn.iocoder.yudao.module.maritime.dal.dataobject.fee.SelectedOptionalFee;
import cn.iocoder.yudao.module.maritime.dal.dataobject.session.CourseSessionDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.sessionFeeConfig.SessionFeeConfigDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.sessionVenue.SessionVenueDO;
import cn.iocoder.yudao.module.maritime.dal.mysql.course.CourseMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.enrollment.EnrollmentMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.session.CourseSessionMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.sessionFeeConfig.SessionFeeConfigMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.sessionVenue.SessionVenueMapper;
import cn.iocoder.yudao.module.maritime.service.course.CourseCategoryServiceImpl;
import cn.iocoder.yudao.module.maritime.service.sessionVenue.SessionVenueServiceImpl;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.module.maritime.enums.ErrorCodeConstants.CERT_UPDATE_VERSION_CONFLICT;
import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link CertUpdateBatchServiceImpl} 的单元测试
 */
@Import({CertUpdateBatchServiceImpl.class, SessionVenueServiceImpl.class, CourseCategoryServiceImpl.class})
public class CertUpdateBatchServiceImplTest extends BaseDbUnitTest {

    @Resource
    private CertUpdateBatchServiceImpl certUpdateBatchService;
    @Resource
    private CourseSessionMapper courseSessionMapper;
    @Resource
    private SessionFeeConfigMapper sessionFeeConfigMapper;
    @Resource
    private SessionVenueMapper sessionVenueMapper;
    @Resource
    private CourseMapper courseMapper;
    @Resource
    private EnrollmentMapper enrollmentMapper;

    private Long createCourse(String name) {
        CourseDO course = new CourseDO();
        course.setName(name);
        course.setCategoryId(1L);
        course.setStatus(1);
        course.setSortOrder(0);
        courseMapper.insert(course);
        return course.getId();
    }

    private List<OptionalFeeItem> buildItems() {
        Long z01 = createCourse("基本安全培训更新（Z01）");
        Long z02 = createCourse("精通艇筏和救助艇培训更新（Z02）");
        Long z04 = createCourse("高级消防培训更新（Z04）");
        return new ArrayList<>(List.of(
                OptionalFeeItem.builder().code("Z01").name("基本安全更新")
                        .amount(new BigDecimal("400")).courseId(z01).enabled(true)
                        .dateOptions(new ArrayList<>()).build(),
                OptionalFeeItem.builder().code("Z02").name("精通艇筏更新")
                        .amount(new BigDecimal("200")).courseId(z02).enabled(true)
                        .dateOptions(new ArrayList<>()).build(),
                OptionalFeeItem.builder().code("Z04").name("高级消防更新")
                        .amount(new BigDecimal("200")).courseId(z04).enabled(true)
                        .dateOptions(new ArrayList<>()).build()));
    }

    private CertUpdateGeneratePreviewReqVO.Rule rule(String code, int weekday, String period) {
        CertUpdateGeneratePreviewReqVO.Rule rule = new CertUpdateGeneratePreviewReqVO.Rule();
        rule.setCode(code);
        rule.setWeekday(weekday);
        rule.setPeriod(period);
        rule.setEnabled(true);
        return rule;
    }

    @Test
    public void testGeneratePreview_20Dates() {
        CertUpdateGeneratePreviewReqVO reqVO = new CertUpdateGeneratePreviewReqVO();
        reqVO.setStartDate(LocalDate.of(2026, 11, 25));
        reqVO.setEndDate(LocalDate.of(2026, 12, 25));
        reqVO.setItems(buildItems());
        reqVO.setRules(List.of(
                rule("Z02", 3, "AM"),
                rule("Z04", 3, "PM"),
                rule("Z01", 4, "AM"),
                rule("Z01", 5, "AM")));
        reqVO.setClosedDates(Collections.emptyList());

        CertUpdateGeneratePreviewRespVO respVO = certUpdateBatchService.generatePreview(reqVO);

        assertEquals(20, respVO.getTotalCount());
        OptionalFeeItem z01 = respVO.getItems().stream()
                .filter(item -> "Z01".equals(item.getCode())).findFirst().orElseThrow();
        OptionalFeeItem z02 = respVO.getItems().stream()
                .filter(item -> "Z02".equals(item.getCode())).findFirst().orElseThrow();
        OptionalFeeItem z04 = respVO.getItems().stream()
                .filter(item -> "Z04".equals(item.getCode())).findFirst().orElseThrow();
        assertEquals(10, z01.getDateOptions().size());
        assertEquals(5, z02.getDateOptions().size());
        assertEquals(5, z04.getDateOptions().size());
    }

    @Test
    public void testGeneratePreview_z01AllDayPair() {
        CertUpdateGeneratePreviewReqVO reqVO = new CertUpdateGeneratePreviewReqVO();
        reqVO.setStartDate(LocalDate.of(2026, 11, 25));
        reqVO.setEndDate(LocalDate.of(2026, 12, 25));
        reqVO.setItems(buildItems());
        reqVO.setRules(List.of(
                rule("Z02", 3, "AM"),
                rule("Z04", 3, "PM"),
                rule("Z01", 4, "ALL"),
                rule("Z01", 5, "ALL")));
        reqVO.setClosedDates(Collections.emptyList());

        CertUpdateGeneratePreviewRespVO respVO = certUpdateBatchService.generatePreview(reqVO);

        assertEquals(20, respVO.getTotalCount());
        OptionalFeeItem z01 = respVO.getItems().stream()
                .filter(item -> "Z01".equals(item.getCode())).findFirst().orElseThrow();
        assertEquals(10, z01.getDateOptions().size());
        assertTrue(z01.getDateOptions().stream().allMatch(option -> "ALL".equals(option.getPeriod())));
        // 每周四、周五成对出现，且连续
        for (int i = 0; i < z01.getDateOptions().size(); i += 2) {
            LocalDate thursday = LocalDate.parse(z01.getDateOptions().get(i).getDate());
            LocalDate friday = LocalDate.parse(z01.getDateOptions().get(i + 1).getDate());
            assertEquals(DayOfWeek.THURSDAY, thursday.getDayOfWeek());
            assertEquals(DayOfWeek.FRIDAY, friday.getDayOfWeek());
            assertEquals(thursday.plusDays(1), friday);
        }
    }

    @Test
    public void testCreateBatch_success() {
        CertUpdateGeneratePreviewReqVO previewReq = new CertUpdateGeneratePreviewReqVO();
        previewReq.setStartDate(LocalDate.of(2026, 11, 25));
        previewReq.setEndDate(LocalDate.of(2026, 12, 25));
        previewReq.setItems(buildItems());
        previewReq.setRules(List.of(
                rule("Z02", 3, "AM"),
                rule("Z04", 3, "PM"),
                rule("Z01", 4, "AM"),
                rule("Z01", 5, "AM")));
        previewReq.setClosedDates(Collections.emptyList());
        CertUpdateGeneratePreviewRespVO preview = certUpdateBatchService.generatePreview(previewReq);

        CertUpdateBatchSaveReqVO saveReq = new CertUpdateBatchSaveReqVO();
        saveReq.setSessionName("2026年11-12月合格证更新");
        saveReq.setStartDate(previewReq.getStartDate());
        saveReq.setEndDate(previewReq.getEndDate());
        saveReq.setMaxStudents(30);
        saveReq.setSessionStatus("OPEN");
        saveReq.setItems(preview.getItems());
        CertUpdateVenueVO venue = new CertUpdateVenueVO();
        venue.setCampusName("青岛船员培训基地");
        venue.setProvince("山东省");
        venue.setCity("青岛市");
        venue.setDistrict("市北区");
        venue.setAddress("某某路 1 号");
        venue.setLatitude(new BigDecimal("36.067117"));
        venue.setLongitude(new BigDecimal("120.382665"));
        saveReq.setVenue(venue);

        Long id = certUpdateBatchService.createBatch(saveReq);

        CourseSessionDO session = courseSessionMapper.selectById(id);
        assertNotNull(session);
        assertEquals("CERT_UPDATE", session.getSessionType());
        assertEquals(0L, session.getCourseId());
        assertTrue(session.getSessionCode().startsWith("CU-202611-"));
        assertEquals(30, session.getMaxStudents());
        assertEquals(0, session.getEnrolledCount());

        SessionFeeConfigDO feeConfig = sessionFeeConfigMapper.selectBySessionId(id);
        assertNotNull(feeConfig);
        assertEquals(3, feeConfig.getOptionalFeeItems().size());
        assertEquals(0, BigDecimal.ZERO.compareTo(feeConfig.getTuitionAmount()));
        assertEquals(0, BigDecimal.ZERO.compareTo(feeConfig.getDepositAmount()));

        SessionVenueDO savedVenue = sessionVenueMapper.selectBySessionId(id);
        assertNotNull(savedVenue);
        assertEquals("青岛船员培训基地", savedVenue.getCampusName());
        assertEquals("青岛市", savedVenue.getCity());
    }

    @Test
    public void testUpdateBatch_versionConflict() {
        CertUpdateGeneratePreviewReqVO previewReq = new CertUpdateGeneratePreviewReqVO();
        previewReq.setStartDate(LocalDate.of(2026, 11, 25));
        previewReq.setEndDate(LocalDate.of(2026, 12, 25));
        previewReq.setItems(buildItems());
        previewReq.setRules(List.of(rule("Z02", 3, "AM"), rule("Z01", 4, "AM")));
        previewReq.setClosedDates(Collections.emptyList());
        CertUpdateGeneratePreviewRespVO preview = certUpdateBatchService.generatePreview(previewReq);

        CertUpdateBatchSaveReqVO saveReq = new CertUpdateBatchSaveReqVO();
        saveReq.setSessionName("版本冲突测试");
        saveReq.setStartDate(previewReq.getStartDate());
        saveReq.setEndDate(previewReq.getEndDate());
        saveReq.setMaxStudents(30);
        saveReq.setSessionStatus("OPEN");
        saveReq.setItems(preview.getItems());
        Long id = certUpdateBatchService.createBatch(saveReq);

        saveReq.setId(id);
        saveReq.setUpdateTime(LocalDateTime.of(2000, 1, 1, 0, 0));
        assertServiceException(() -> certUpdateBatchService.updateBatch(saveReq),
                CERT_UPDATE_VERSION_CONFLICT);
    }

    @Test
    public void testGetCurrentSessionForApp() {
        CourseSessionDO session = CourseSessionDO.builder()
                .courseId(0L)
                .sessionType("CERT_UPDATE")
                .sessionCode("CU-" + System.nanoTime())
                .sessionName("当前月班")
                .durationDays(10)
                .startDate(LocalDate.now().minusDays(1))
                .endDate(LocalDate.now().plusDays(10))
                .maxStudents(30)
                .enrolledCount(5)
                .sessionStatus("OPEN")
                .build();
        courseSessionMapper.insert(session);

        Long z01 = createCourse("基本安全培训更新（Z01）");
        SessionFeeConfigDO feeConfig = new SessionFeeConfigDO();
        feeConfig.setSessionId(session.getId());
        feeConfig.setTuitionAmount(BigDecimal.ZERO);
        feeConfig.setDepositAmount(BigDecimal.ZERO);
        feeConfig.setIsGrouponEnabled(false);
        feeConfig.setGrouponDiscountAmount(BigDecimal.ZERO);
        feeConfig.setGrouponRequiredCount(3);
        feeConfig.setGrouponExpireHours(24);
        feeConfig.setGrouponFailDiscountAmount(BigDecimal.ZERO);
        feeConfig.setIsDepositRefundable(false);
        feeConfig.setBalanceDueDaysBeforeStart(0);
        feeConfig.setOptionalFeeItems(List.of(OptionalFeeItem.builder()
                .code("Z01").name("基本安全更新").amount(new BigDecimal("400"))
                .courseId(z01).enabled(true)
                .dateOptions(List.of(
                        cn.iocoder.yudao.module.maritime.dal.dataobject.fee.OptionalFeeDateOption.builder()
                                .date(LocalDate.now().plusDays(1).toString()).period("AM").status("OPEN").build()))
                .build()));
        sessionFeeConfigMapper.insert(feeConfig);

        AppCertUpdateSessionRespVO respVO = certUpdateBatchService.getCurrentSessionForApp();
        assertEquals("当前月班", respVO.getTitle());
        assertEquals(25, respVO.getRemainingCount());
        assertEquals(1, respVO.getItems().size());
        assertEquals("Z01", respVO.getItems().get(0).getCode());
        // 证书项带上关联课程信息，供小程序展示课程介绍
        assertNotNull(respVO.getItems().get(0).getCourse());
        assertEquals(z01, respVO.getItems().get(0).getCourse().getId());
        assertEquals("基本安全培训更新（Z01）", respVO.getItems().get(0).getCourse().getName());
    }

    @Test
    public void testGetDateStats_twoCoursesPaid() {
        CourseSessionDO session = CourseSessionDO.builder()
                .courseId(0L)
                .sessionType("CERT_UPDATE")
                .sessionCode("CU-" + System.nanoTime())
                .sessionName("2026年12月合格证更新")
                .durationDays(31)
                .startDate(LocalDate.now())
                .endDate(LocalDate.now().plusDays(30))
                .maxStudents(30)
                .enrolledCount(1)
                .sessionStatus("OPEN")
                .build();
        courseSessionMapper.insert(session);

        // 一张报名单选中 Z01 + Z02，合计 600 元，已通过一张 FULL 订单支付
        EnrollmentDO enrollment = EnrollmentDO.builder()
                .enrollmentNo("EN" + System.nanoTime())
                .memberId(1L)
                .sessionId(session.getId())
                .realName("张三")
                .idCard("110101199001011234")
                .phone("13800138000")
                .totalAmount(new BigDecimal("600.00"))
                .depositAmountSnapshot(BigDecimal.ZERO)
                .balanceAmount(BigDecimal.ZERO)
                .paidAmount(new BigDecimal("600.00"))
                .enrollmentStatus("PAID_OFF")
                .selectedOptionalFees(List.of(
                        SelectedOptionalFee.builder().code("Z01").name("基本安全更新")
                                .amount(new BigDecimal("400.00")).date("2026-12-15").period("AM").build(),
                        SelectedOptionalFee.builder().code("Z02").name("精通艇筏更新")
                                .amount(new BigDecimal("200.00")).date("2026-12-16").period("AM").build()))
                .build();
        enrollmentMapper.insert(enrollment);

        List<CertUpdateDateStatsRespVO> stats = certUpdateBatchService.getDateStats(session.getId());

        // 两门课程各自所在日期都应计入「已选/已支付」，且不会重复累加同一张订单
        assertEquals(2, stats.size());
        assertEquals(1, stats.get(0).getSelectedCount());
        assertEquals(1, stats.get(0).getPaidCount());
        assertEquals(1, stats.get(1).getSelectedCount());
        assertEquals(1, stats.get(1).getPaidCount());
    }

}
