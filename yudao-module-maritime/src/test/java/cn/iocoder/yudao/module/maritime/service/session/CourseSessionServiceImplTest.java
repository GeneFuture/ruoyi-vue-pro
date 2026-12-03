package cn.iocoder.yudao.module.maritime.service.session;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.maritime.controller.admin.session.vo.CourseSessionPageReqVO;
import cn.iocoder.yudao.module.maritime.controller.admin.session.vo.CourseSessionSaveReqVO;
import cn.iocoder.yudao.module.maritime.controller.app.session.vo.AppSessionPageReqVO;
import cn.iocoder.yudao.module.maritime.controller.app.session.vo.AppSessionRespVO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.course.CourseCategoryDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.course.CourseDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.fee.OptionalFeeItem;
import cn.iocoder.yudao.module.maritime.dal.dataobject.session.CourseSessionDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.sessionFeeConfig.SessionFeeConfigDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.sessionVenue.SessionVenueDO;
import cn.iocoder.yudao.module.maritime.dal.mysql.course.CourseCategoryMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.course.CourseMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.session.CourseSessionMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.sessionFeeConfig.SessionFeeConfigMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.sessionVenue.SessionVenueMapper;
import cn.iocoder.yudao.module.maritime.service.course.CourseCategoryServiceImpl;
import cn.iocoder.yudao.module.maritime.service.feeTemplate.FeeTemplateService;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link CourseSessionServiceImpl} 的单元测试类
 *
 * 重点覆盖：班期编号由系统自动生成、创建后不可修改、序号不复用（含已软删除的班期）。
 */
@Import({CourseSessionServiceImpl.class, CourseCategoryServiceImpl.class})
public class CourseSessionServiceImplTest extends BaseDbUnitTest {

    @Resource
    private CourseSessionServiceImpl courseSessionService;
    @Resource
    private CourseSessionMapper courseSessionMapper;
    @Resource
    private CourseMapper courseMapper;
    @Resource
    private CourseCategoryMapper courseCategoryMapper;
    @Resource
    private SessionFeeConfigMapper sessionFeeConfigMapper;
    @Resource
    private SessionVenueMapper sessionVenueMapper;

    @MockitoBean
    private FeeTemplateService feeTemplateService;

    /** createCourse 创建的课程分类编号，供分类筛选相关用例复用 */
    private Long createdCategoryId;

    private Long createCourse() {
        CourseCategoryDO category = new CourseCategoryDO();
        category.setName("适任培训");
        category.setParentId(0L);
        category.setSort(0);
        category.setStatus(1);
        courseCategoryMapper.insert(category);
        createdCategoryId = category.getId();

        CourseDO course = new CourseDO();
        course.setName("测试课程");
        course.setCategoryId(category.getId());
        course.setStatus(1);
        course.setSortOrder(0);
        courseMapper.insert(course);
        return course.getId();
    }

    private static String codePrefix(Long courseId) {
        return "C" + Long.toString(courseId, 36).toUpperCase(Locale.ROOT) + "-202610-";
    }

    private CourseSessionSaveReqVO buildReqVO(Long courseId) {
        CourseSessionSaveReqVO reqVO = new CourseSessionSaveReqVO();
        reqVO.setCourseId(courseId);
        reqVO.setStartDate(LocalDate.of(2026, 10, 15));
        reqVO.setEndDate(LocalDate.of(2026, 11, 15));
        reqVO.setDurationDays(30);
        reqVO.setMaxStudents(30);
        reqVO.setSessionStatus("DRAFT");
        return reqVO;
    }

    @Test
    public void testCreateCourseSession_generateSessionCode() {
        Long courseId = createCourse();
        String prefix = codePrefix(courseId);

        // 前端传入的编号应被忽略，由系统按课程 + 开班月份生成
        CourseSessionSaveReqVO reqVO = buildReqVO(courseId);
        reqVO.setSessionCode("MANUAL-CODE");
        Long id01 = courseSessionService.createCourseSession(reqVO);
        assertEquals(prefix + "001", courseSessionMapper.selectById(id01).getSessionCode());

        // 同课程同月份递增
        Long id02 = courseSessionService.createCourseSession(buildReqVO(courseId));
        assertEquals(prefix + "002", courseSessionMapper.selectById(id02).getSessionCode());
    }

    @Test
    public void testCreateCourseSession_sequenceNotReusedAfterDelete() {
        Long courseId = createCourse();
        String prefix = codePrefix(courseId);

        Long id01 = courseSessionService.createCourseSession(buildReqVO(courseId));
        assertEquals(prefix + "001", courseSessionMapper.selectById(id01).getSessionCode());

        // 软删除后，编号不能被重新使用，否则同编号第二次删除会撞 (session_code, deleted) 唯一键
        courseSessionService.deleteCourseSession(id01);
        Long id02 = courseSessionService.createCourseSession(buildReqVO(courseId));
        assertEquals(prefix + "002", courseSessionMapper.selectById(id02).getSessionCode());
    }

    @Test
    public void testSelectOpenByCourseId_excludeExpiredDeadline() {
        Long courseId = createCourse();
        LocalDate today = LocalDate.now();
        // 已过报名截止：不返回
        courseSessionMapper.insert(CourseSessionDO.builder()
                .courseId(courseId).sessionType("NORMAL").sessionCode("N-209903-001")
                .durationDays(5).startDate(today.plusDays(10)).endDate(today.plusDays(15))
                .enrollmentDeadline(today.minusDays(1))
                .maxStudents(20).enrolledCount(0).sessionStatus("OPEN").build());
        // 截止日当天：仍可报名
        courseSessionMapper.insert(CourseSessionDO.builder()
                .courseId(courseId).sessionType("NORMAL").sessionCode("N-209903-002")
                .durationDays(5).startDate(today.plusDays(20)).endDate(today.plusDays(25))
                .enrollmentDeadline(today)
                .maxStudents(20).enrolledCount(0).sessionStatus("OPEN").build());
        // 未设置截止日期：可报名
        courseSessionMapper.insert(CourseSessionDO.builder()
                .courseId(courseId).sessionType("NORMAL").sessionCode("N-209903-003")
                .durationDays(5).startDate(today.plusDays(30)).endDate(today.plusDays(35))
                .maxStudents(20).enrolledCount(0).sessionStatus("OPEN").build());

        List<CourseSessionDO> sessions = courseSessionMapper.selectOpenByCourseId(courseId);
        assertEquals(2, sessions.size());
        assertTrue(sessions.stream().allMatch(session -> session.getEnrollmentDeadline() == null
                || !session.getEnrollmentDeadline().isBefore(today)));
    }

    @Test
    public void testGetCourseSessionPage_filterByCategory() {
        Long courseId = createCourse();
        CourseSessionDO session = CourseSessionDO.builder()
                .courseId(courseId).sessionType("NORMAL").sessionCode("N-209902-001")
                .sessionName("普通班").durationDays(5)
                .startDate(LocalDate.now().plusDays(7)).endDate(LocalDate.now().plusDays(12))
                .maxStudents(20).enrolledCount(1).sessionStatus("OPEN").build();
        courseSessionMapper.insert(session);
        sessionVenueMapper.insert(SessionVenueDO.builder()
                .sessionId(session.getId()).campusName("青岛船员培训基地").city("青岛市").build());

        // 命中分类：返回班期，并回填课程名称、分类名称与学校名称
        CourseSessionPageReqVO reqVO = new CourseSessionPageReqVO();
        reqVO.setPageNo(1);
        reqVO.setPageSize(10);
        reqVO.setCategoryId(createdCategoryId);
        PageResult<CourseSessionDO> page = courseSessionService.getCourseSessionPage(reqVO);
        assertEquals(1, page.getTotal());
        CourseSessionDO row = page.getList().get(0);
        assertEquals(courseId, row.getCourseId());
        assertEquals("测试课程", row.getCourseName());
        assertEquals("适任培训", row.getCategoryName());
        assertEquals("青岛船员培训基地", row.getSchoolName());

        // 分类下没有课程：直接返回空页
        reqVO.setCategoryId(createdCategoryId + 999);
        assertEquals(0, courseSessionService.getCourseSessionPage(reqVO).getTotal());
    }

    @Test
    public void testGetCourseSessionPageForApp_includeCertUpdate() {
        Long courseId = createCourse();

        // 普通班期
        CourseSessionDO normal = CourseSessionDO.builder()
                .courseId(courseId).sessionType("NORMAL").sessionCode("N-209901-001")
                .sessionName("普通班").durationDays(5)
                .startDate(LocalDate.now().plusDays(7)).endDate(LocalDate.now().plusDays(12))
                .maxStudents(20).enrolledCount(1).sessionStatus("OPEN").build();
        courseSessionMapper.insert(normal);
        sessionFeeConfigMapper.insert(buildFeeConfig(normal.getId(), new BigDecimal("1000.00"),
                new BigDecimal("200.00")));

        // 合格证更新月班：course_id = 0，价格取证书项最低价
        CourseSessionDO cert = CourseSessionDO.builder()
                .courseId(0L).sessionType("CERT_UPDATE").sessionCode("CU-209901-001")
                .sessionName("2026年12月合格证更新").durationDays(31)
                .startDate(LocalDate.now().plusDays(10)).endDate(LocalDate.now().plusDays(40))
                .maxStudents(30).enrolledCount(0).sessionStatus("OPEN").build();
        courseSessionMapper.insert(cert);
        SessionFeeConfigDO certFeeConfig = buildFeeConfig(cert.getId(), BigDecimal.ZERO, BigDecimal.ZERO);
        certFeeConfig.setOptionalFeeItems(List.of(
                OptionalFeeItem.builder().code("Z01").name("基本安全更新")
                        .amount(new BigDecimal("400.00")).courseId(courseId).enabled(true).build(),
                OptionalFeeItem.builder().code("Z02").name("精通艇筏更新")
                        .amount(new BigDecimal("200.00")).courseId(courseId).enabled(true).build()));
        sessionFeeConfigMapper.insert(certFeeConfig);

        // 不带筛选：普通班期和合格证更新月班都要出现在开班计划
        PageResult<AppSessionRespVO> page = courseSessionService.getCourseSessionPageForApp(
                new AppSessionPageReqVO());
        assertEquals(2, page.getTotal());
        assertTrue(page.getList().stream().anyMatch(vo -> "NORMAL".equals(vo.getSessionType())));
        AppSessionRespVO certVO = page.getList().stream()
                .filter(vo -> "CERT_UPDATE".equals(vo.getSessionType()))
                .findFirst().orElseThrow();
        assertEquals("2026年12月合格证更新", certVO.getCourseName());
        assertEquals("合格证更新", certVO.getCertificateType());
        assertEquals(0, new BigDecimal("200.00").compareTo(certVO.getPriceFrom()));

        // 按证书类型筛选：证书项关联课程命中的合格证更新月班也要返回
        AppSessionPageReqVO filterReqVO = new AppSessionPageReqVO();
        filterReqVO.setCertificateType("适任培训");
        PageResult<AppSessionRespVO> filtered = courseSessionService.getCourseSessionPageForApp(filterReqVO);
        assertEquals(2, filtered.getTotal());
        assertTrue(filtered.getList().stream().anyMatch(vo -> "CERT_UPDATE".equals(vo.getSessionType())));
    }

    @Test
    public void testGetCourseSessionPageForApp_includeStartedCertUpdate() {
        Long courseId = createCourse();

        // 已开始但未结束的月班：开始时仍可报名后续日期，应出现在开班计划
        CourseSessionDO cert = CourseSessionDO.builder()
                .courseId(0L).sessionType("CERT_UPDATE").sessionCode("CU-209901-002")
                .sessionName("本月合格证更新").durationDays(31)
                .startDate(LocalDate.now().minusDays(5)).endDate(LocalDate.now().plusDays(10))
                .maxStudents(30).enrolledCount(0).sessionStatus("OPEN").build();
        courseSessionMapper.insert(cert);
        SessionFeeConfigDO certFeeConfig = buildFeeConfig(cert.getId(), BigDecimal.ZERO, BigDecimal.ZERO);
        certFeeConfig.setOptionalFeeItems(List.of(
                OptionalFeeItem.builder().code("Z01").name("基本安全更新")
                        .amount(new BigDecimal("400.00")).courseId(courseId).enabled(true).build()));
        sessionFeeConfigMapper.insert(certFeeConfig);

        // 不带筛选
        PageResult<AppSessionRespVO> page = courseSessionService.getCourseSessionPageForApp(
                new AppSessionPageReqVO());
        assertTrue(page.getList().stream().anyMatch(vo -> cert.getId().equals(vo.getId())));

        // 按当前月份筛选：月班区间与所选月份重叠，也要返回
        AppSessionPageReqVO monthReqVO = new AppSessionPageReqVO();
        monthReqVO.setMonth(YearMonth.now().toString());
        PageResult<AppSessionRespVO> monthPage = courseSessionService.getCourseSessionPageForApp(monthReqVO);
        assertTrue(monthPage.getList().stream().anyMatch(vo -> cert.getId().equals(vo.getId())));
    }

    private SessionFeeConfigDO buildFeeConfig(Long sessionId, BigDecimal tuitionAmount, BigDecimal depositAmount) {
        SessionFeeConfigDO feeConfig = new SessionFeeConfigDO();
        feeConfig.setSessionId(sessionId);
        feeConfig.setTuitionAmount(tuitionAmount);
        feeConfig.setDepositAmount(depositAmount);
        feeConfig.setIsGrouponEnabled(false);
        feeConfig.setGrouponDiscountAmount(BigDecimal.ZERO);
        feeConfig.setGrouponRequiredCount(3);
        feeConfig.setGrouponExpireHours(24);
        feeConfig.setGrouponFailDiscountAmount(BigDecimal.ZERO);
        feeConfig.setIsDepositRefundable(false);
        feeConfig.setBalanceDueDaysBeforeStart(0);
        return feeConfig;
    }

    @Test
    public void testUpdateCourseSession_sessionCodeImmutable() {
        Long courseId = createCourse();
        String code = codePrefix(courseId) + "001";
        Long id = courseSessionService.createCourseSession(buildReqVO(courseId));
        assertEquals(code, courseSessionMapper.selectById(id).getSessionCode());

        // 即使前端回传了不同的编号，也不允许修改
        CourseSessionSaveReqVO updateReqVO = buildReqVO(courseId);
        updateReqVO.setId(id);
        updateReqVO.setSessionCode("HACKED-CODE");
        courseSessionService.updateCourseSession(updateReqVO);
        assertEquals(code, courseSessionMapper.selectById(id).getSessionCode());
    }

}
