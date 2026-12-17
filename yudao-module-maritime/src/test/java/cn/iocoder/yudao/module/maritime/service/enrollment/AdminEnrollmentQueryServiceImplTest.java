package cn.iocoder.yudao.module.maritime.service.enrollment;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.maritime.controller.admin.enrollment.vo.EnrollmentExcelVO;
import cn.iocoder.yudao.module.maritime.controller.admin.enrollment.vo.EnrollmentPageReqVO;
import cn.iocoder.yudao.module.maritime.controller.admin.enrollment.vo.EnrollmentRespVO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.course.CourseDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.enrollment.EnrollmentDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.fee.SelectedOptionalFee;
import cn.iocoder.yudao.module.maritime.dal.dataobject.grouponRecord.GrouponRecordDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.session.CourseSessionDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.sessionVenue.SessionVenueDO;
import cn.iocoder.yudao.module.maritime.dal.mysql.course.CourseMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.enrollment.EnrollmentMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.grouponRecord.GrouponRecordMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.session.CourseSessionMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.sessionVenue.SessionVenueMapper;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * {@link AdminEnrollmentQueryServiceImpl} 的单元测试类
 *
 * 重点覆盖：报名记录列表/详情把内部 ID 组装成课程、班期、拼团可读信息。
 */
@Import(AdminEnrollmentQueryServiceImpl.class)
public class AdminEnrollmentQueryServiceImplTest extends BaseDbUnitTest {

    @Resource
    private AdminEnrollmentQueryServiceImpl adminEnrollmentQueryService;
    @Resource
    private EnrollmentMapper enrollmentMapper;
    @Resource
    private CourseSessionMapper courseSessionMapper;
    @Resource
    private CourseMapper courseMapper;
    @Resource
    private GrouponRecordMapper grouponRecordMapper;
    @Resource
    private SessionVenueMapper sessionVenueMapper;

    @Test
    public void testGetEnrollment_success() {
        EnrollmentDO enrollment = insertEnrollment();

        EnrollmentRespVO detail = adminEnrollmentQueryService.getEnrollment(enrollment.getId());

        assertNotNull(detail);
        assertEquals("基本安全培训", detail.getCourseName());
        assertEquals("STCW-202607-001", detail.getSessionCode());
        assertEquals("A班", detail.getSessionName());
        assertEquals("青岛船员培训基地", detail.getSchoolName());
        assertNull(detail.getSelectedCourseDates());
        assertEquals(LocalDate.of(2026, 11, 2), detail.getSessionStartDate());
        assertEquals("GRP-TEST-001", detail.getGrouponInviteCode());
        assertEquals("IN_PROGRESS", detail.getGrouponStatus());
        assertEquals("1101**********2345", detail.getIdCardMasked());
        assertEquals("110101199002022345", detail.getIdCard());
    }

    @Test
    public void testGetEnrollmentExportList_idCardNotMasked() {
        EnrollmentDO enrollment = insertEnrollment();
        EnrollmentPageReqVO reqVO = new EnrollmentPageReqVO();
        reqVO.setPageNo(1);
        reqVO.setPageSize(10);

        List<EnrollmentExcelVO> list = adminEnrollmentQueryService.getEnrollmentExportList(reqVO);

        assertEquals(1, list.size());
        EnrollmentExcelVO row = list.get(0);
        assertEquals("110101199002022345", row.getIdCard());
        assertEquals("女", row.getGender());
        assertEquals("基本安全培训", row.getCourseName());
        assertNull(row.getSelectedCourseDates());
    }

    @Test
    public void testGetEnrollment_certUpdateSelectedCourseNames() {
        CourseSessionDO session = CourseSessionDO.builder()
                .courseId(0L)
                .sessionType("CERT_UPDATE")
                .sessionCode("CU-202611-001")
                .sessionName("2026年11-12月合格证更新")
                .durationDays(1)
                .startDate(LocalDate.of(2026, 11, 2))
                .endDate(LocalDate.of(2026, 11, 30))
                .maxStudents(100)
                .enrolledCount(1)
                .sessionStatus("OPEN")
                .build();
        courseSessionMapper.insert(session);
        sessionVenueMapper.insert(SessionVenueDO.builder()
                .sessionId(session.getId())
                .campusName("青岛船员培训基地")
                .build());

        EnrollmentDO enrollment = EnrollmentDO.builder()
                .enrollmentNo("EN202611020002")
                .memberId(101L)
                .sessionId(session.getId())
                .realName("李四")
                .idCard("110101199103033456")
                .phone("13900000000")
                .totalAmount(new BigDecimal("600.00"))
                .depositAmountSnapshot(BigDecimal.ZERO)
                .balanceAmount(BigDecimal.ZERO)
                .paidAmount(new BigDecimal("600.00"))
                .enrollmentStatus("PAID_OFF")
                .selectedOptionalFees(List.of(
                        SelectedOptionalFee.builder().code("Z01").name("基本安全更新")
                                .date("2026-11-26").endDate("2026-11-27").period("ALL").build(),
                        SelectedOptionalFee.builder().code("Z02").name("精通艇筏更新")
                                .date("2026-11-28").period("AM").build()))
                .build();
        enrollmentMapper.insert(enrollment);

        EnrollmentRespVO detail = adminEnrollmentQueryService.getEnrollment(enrollment.getId());

        assertEquals("基本安全更新、精通艇筏更新", detail.getCourseName());
        assertEquals("基本安全更新：2026-11-26~2026-11-27 全天；精通艇筏更新：2026-11-28 上午",
                detail.getSelectedCourseDates());
        assertEquals("青岛船员培训基地", detail.getSchoolName());
        EnrollmentPageReqVO reqVO = new EnrollmentPageReqVO();
        reqVO.setPageNo(1);
        reqVO.setPageSize(10);
        List<EnrollmentExcelVO> excelList = adminEnrollmentQueryService.getEnrollmentExportList(reqVO);
        assertEquals(1, excelList.size());
        assertEquals("基本安全更新、精通艇筏更新", excelList.get(0).getCourseName());
        assertEquals("基本安全更新：2026-11-26~2026-11-27 全天；精通艇筏更新：2026-11-28 上午",
                excelList.get(0).getSelectedCourseDates());
        assertEquals("110101199103033456", excelList.get(0).getIdCard());
        assertEquals("男", excelList.get(0).getGender());
    }

    @Test
    public void testGetEnrollmentPage_success() {
        insertEnrollment();
        EnrollmentPageReqVO reqVO = new EnrollmentPageReqVO();
        reqVO.setPageNo(1);
        reqVO.setPageSize(10);

        PageResult<EnrollmentRespVO> page = adminEnrollmentQueryService.getEnrollmentPage(reqVO);

        assertEquals(1, page.getTotal());
        EnrollmentRespVO row = page.getList().get(0);
        assertEquals("张三", row.getRealName());
        assertEquals("基本安全培训", row.getCourseName());
        assertEquals("GRP-TEST-001", row.getGrouponInviteCode());
        assertNull(row.getIdCard());
    }

    private EnrollmentDO insertEnrollment() {
        CourseDO course = CourseDO.builder()
                .name("基本安全培训")
                .categoryId(1L)
                .status(1)
                .sortOrder(0)
                .build();
        courseMapper.insert(course);

        CourseSessionDO session = CourseSessionDO.builder()
                .courseId(course.getId())
                .sessionCode("STCW-202607-001")
                .sessionName("A班")
                .durationDays(5)
                .startDate(LocalDate.of(2026, 11, 2))
                .endDate(LocalDate.of(2026, 11, 6))
                .maxStudents(30)
                .enrolledCount(1)
                .sessionStatus("OPEN")
                .build();
        courseSessionMapper.insert(session);
        sessionVenueMapper.insert(SessionVenueDO.builder()
                .sessionId(session.getId())
                .campusName("青岛船员培训基地")
                .build());

        GrouponRecordDO groupon = GrouponRecordDO.builder()
                .sessionId(session.getId())
                .inviteCode("GRP-TEST-001")
                .initiatorEnrollmentId(1L)
                .requiredCount(3)
                .currentCount(1)
                .grouponStatus("IN_PROGRESS")
                .expireTime(LocalDateTime.now().plusDays(1))
                .build();
        grouponRecordMapper.insert(groupon);

        EnrollmentDO enrollment = EnrollmentDO.builder()
                .enrollmentNo("EN202611020001")
                .memberId(100L)
                .sessionId(session.getId())
                .grouponRecordId(groupon.getId())
                .realName("张三")
                .idCard("110101199002022345")
                .phone("13800000000")
                .totalAmount(new BigDecimal("3800.00"))
                .depositAmountSnapshot(new BigDecimal("500.00"))
                .balanceAmount(new BigDecimal("3300.00"))
                .paidAmount(new BigDecimal("500.00"))
                .balanceDueDate(LocalDate.of(2026, 10, 30))
                .enrollmentStatus("DEPOSITED")
                .build();
        enrollmentMapper.insert(enrollment);
        return enrollment;
    }

}
