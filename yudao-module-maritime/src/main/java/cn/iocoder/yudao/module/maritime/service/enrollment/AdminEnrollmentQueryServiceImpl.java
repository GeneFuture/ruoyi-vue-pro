package cn.iocoder.yudao.module.maritime.service.enrollment;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.maritime.controller.admin.enrollment.vo.EnrollmentExcelVO;
import cn.iocoder.yudao.module.maritime.controller.admin.enrollment.vo.EnrollmentPageReqVO;
import cn.iocoder.yudao.module.maritime.controller.admin.enrollment.vo.EnrollmentRespVO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.course.CourseDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.enrollment.EnrollmentDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.fee.SelectedOptionalFee;
import cn.iocoder.yudao.module.maritime.enums.CertUpdatePeriodEnum;
import cn.iocoder.yudao.module.maritime.enums.CourseSessionTypeEnum;
import cn.iocoder.yudao.module.maritime.dal.dataobject.grouponRecord.GrouponRecordDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.session.CourseSessionDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.sessionVenue.SessionVenueDO;
import cn.iocoder.yudao.module.maritime.dal.mysql.course.CourseMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.enrollment.EnrollmentMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.grouponRecord.GrouponRecordMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.session.CourseSessionMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.sessionVenue.SessionVenueMapper;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 管理后台 - 报名记录查询 Service 实现类
 *
 * @author Gene Ye
 */
@Service
@Validated
public class AdminEnrollmentQueryServiceImpl implements AdminEnrollmentQueryService {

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

    @Override
    public EnrollmentRespVO getEnrollment(Long id) {
        EnrollmentDO enrollment = enrollmentMapper.selectById(id);
        if (enrollment == null) {
            return null;
        }
        EnrollmentRespVO vo = convertList(Collections.singletonList(enrollment)).get(0);
        // 详情接口返回明文身份证号，供后台复制；列表接口不返回该字段
        vo.setIdCard(enrollment.getIdCard());
        return vo;
    }

    @Override
    public PageResult<EnrollmentRespVO> getEnrollmentPage(EnrollmentPageReqVO pageReqVO) {
        PageResult<EnrollmentDO> pageResult = enrollmentMapper.selectPage(pageReqVO);
        return new PageResult<>(convertList(pageResult.getList()), pageResult.getTotal());
    }

    @Override
    public List<EnrollmentExcelVO> getEnrollmentExportList(EnrollmentPageReqVO pageReqVO) {
        PageResult<EnrollmentDO> pageResult = enrollmentMapper.selectPage(pageReqVO);
        List<EnrollmentDO> enrollments = pageResult.getList();
        if (CollUtil.isEmpty(enrollments)) {
            return Collections.emptyList();
        }
        Set<Long> sessionIds = enrollments.stream()
                .map(EnrollmentDO::getSessionId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, CourseSessionDO> sessionMap = getSessionMap(sessionIds);
        Set<Long> courseIds = sessionMap.values().stream()
                .map(CourseSessionDO::getCourseId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, CourseDO> courseMap = getCourseMap(courseIds);
        return enrollments.stream()
                .map(enrollment -> convertExcel(enrollment, sessionMap, courseMap))
                .collect(Collectors.toList());
    }

    private EnrollmentExcelVO convertExcel(EnrollmentDO enrollment,
                                           Map<Long, CourseSessionDO> sessionMap,
                                           Map<Long, CourseDO> courseMap) {
        EnrollmentExcelVO vo = BeanUtils.toBean(enrollment, EnrollmentExcelVO.class);
        // 导出必须使用完整身份证号，不能脱敏
        vo.setIdCard(enrollment.getIdCard());
        vo.setGender(deriveGender(enrollment.getIdCard()));
        CourseSessionDO session = sessionMap.get(enrollment.getSessionId());
        if (session != null) {
            vo.setSessionCode(session.getSessionCode());
            vo.setSessionName(session.getSessionName());
            vo.setSessionStartDate(session.getStartDate());
            CourseDO course = courseMap.get(session.getCourseId());
            if (course != null) {
                vo.setCourseName(course.getName());
            } else if (CourseSessionTypeEnum.CERT_UPDATE.getType().equals(session.getSessionType())) {
                // 合格证更新月班没有单一课程，导出所选证书名称
                vo.setCourseName(formatSelectedCertNames(enrollment.getSelectedOptionalFees()));
                // 每张证书的上课日期/时段保存在报名快照中，按证书逐项拼出便于核对
                vo.setSelectedCourseDates(formatSelectedCertDates(enrollment.getSelectedOptionalFees()));
            }
        }
        return vo;
    }

    /**
     * 批量查询关联数据，避免逐条查询造成 N+1
     */
    private List<EnrollmentRespVO> convertList(List<EnrollmentDO> enrollments) {
        if (CollUtil.isEmpty(enrollments)) {
            return Collections.emptyList();
        }
        Set<Long> sessionIds = enrollments.stream()
                .map(EnrollmentDO::getSessionId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, CourseSessionDO> sessionMap = getSessionMap(sessionIds);

        Set<Long> courseIds = sessionMap.values().stream()
                .map(CourseSessionDO::getCourseId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, CourseDO> courseMap = getCourseMap(courseIds);

        Set<Long> grouponIds = enrollments.stream()
                .map(EnrollmentDO::getGrouponRecordId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, GrouponRecordDO> grouponMap = getGrouponMap(grouponIds);

        Map<Long, SessionVenueDO> venueMap = sessionVenueMapper.selectMapBySessionIds(sessionIds);

        return enrollments.stream()
                .map(enrollment -> convert(enrollment, sessionMap, courseMap, grouponMap, venueMap))
                .collect(Collectors.toList());
    }

    private EnrollmentRespVO convert(EnrollmentDO enrollment,
                                     Map<Long, CourseSessionDO> sessionMap,
                                     Map<Long, CourseDO> courseMap,
                                     Map<Long, GrouponRecordDO> grouponMap,
                                     Map<Long, SessionVenueDO> venueMap) {
        EnrollmentRespVO vo = BeanUtils.toBean(enrollment, EnrollmentRespVO.class);
        // 明文身份证号仅详情接口返回，列表接口不返回
        vo.setIdCard(null);
        // 身份证脱敏：前 4 后 4，中间固定 10 个 *
        String idCard = enrollment.getIdCard();
        if (StrUtil.isNotBlank(idCard) && idCard.length() >= 8) {
            vo.setIdCardMasked(idCard.substring(0, 4) + "**********"
                    + idCard.substring(idCard.length() - 4));
        }

        CourseSessionDO session = sessionMap.get(enrollment.getSessionId());
        if (session != null) {
            vo.setSessionCode(session.getSessionCode());
            vo.setSessionName(session.getSessionName());
            vo.setSessionStartDate(session.getStartDate());
            CourseDO course = courseMap.get(session.getCourseId());
            if (course != null) {
                vo.setCourseName(course.getName());
            } else if (CourseSessionTypeEnum.CERT_UPDATE.getType().equals(session.getSessionType())) {
                // 合格证更新月班没有单一课程，用所选证书名称展示/导出“报了哪些课程”
                vo.setCourseName(formatSelectedCertNames(enrollment.getSelectedOptionalFees()));
                // 后台详情「摘要」需要证书对应的上课日期和时段
                vo.setSelectedCourseDates(formatSelectedCertDates(enrollment.getSelectedOptionalFees()));
            }
        }

        SessionVenueDO venue = venueMap.get(enrollment.getSessionId());
        if (venue != null) {
            vo.setSchoolName(StrUtil.blankToDefault(venue.getCampusName(), null));
        }

        GrouponRecordDO groupon = grouponMap.get(enrollment.getGrouponRecordId());
        if (groupon != null) {
            vo.setGrouponInviteCode(groupon.getInviteCode());
            vo.setGrouponStatus(groupon.getGrouponStatus());
        }
        return vo;
    }

    private String formatSelectedCertNames(List<SelectedOptionalFee> selectedFees) {
        if (CollUtil.isEmpty(selectedFees)) {
            return null;
        }
        String names = selectedFees.stream()
                .map(fee -> StrUtil.blankToDefault(fee.getName(), fee.getCode()))
                .filter(StrUtil::isNotBlank)
                .collect(Collectors.joining("、"));
        return StrUtil.blankToDefault(names, null);
    }

    /**
     * 从 18 位身份证号第 17 位推导性别：奇数为男，偶数为女
     */
    private String deriveGender(String idCard) {
        if (StrUtil.isBlank(idCard) || idCard.length() < 17) {
            return null;
        }
        char digit = idCard.charAt(16);
        if (!Character.isDigit(digit)) {
            return null;
        }
        return (digit - '0') % 2 == 1 ? "男" : "女";
    }

    /**
     * 格式化合格证更新选中项的“证书：日期 时段”，多项用“；”分隔。
     * 示例：基本安全更新：2026-11-26~2026-11-27 全天；精通艇筏更新：2026-11-28 上午
     */
    private String formatSelectedCertDates(List<SelectedOptionalFee> selectedFees) {
        if (CollUtil.isEmpty(selectedFees)) {
            return null;
        }
        String text = selectedFees.stream()
                .map(this::formatSelectedCertDate)
                .filter(StrUtil::isNotBlank)
                .collect(Collectors.joining("；"));
        return StrUtil.blankToDefault(text, null);
    }

    private String formatSelectedCertDate(SelectedOptionalFee fee) {
        if (fee == null) {
            return null;
        }
        String name = StrUtil.blankToDefault(fee.getName(), fee.getCode());
        String date = StrUtil.trimToEmpty(fee.getDate());
        String endDate = StrUtil.trimToEmpty(fee.getEndDate());
        if (StrUtil.isNotBlank(date) && StrUtil.isNotBlank(endDate) && !Objects.equals(date, endDate)) {
            date = date + "~" + endDate;
        }
        CertUpdatePeriodEnum periodEnum = CertUpdatePeriodEnum.getByPeriod(fee.getPeriod());
        String periodName = periodEnum != null ? periodEnum.getName() : StrUtil.trimToEmpty(fee.getPeriod());
        List<String> dateParts = new ArrayList<>();
        if (StrUtil.isNotBlank(date)) {
            dateParts.add(date);
        }
        if (StrUtil.isNotBlank(periodName)) {
            dateParts.add(periodName);
        }
        String datePart = String.join(" ", dateParts);
        if (StrUtil.isBlank(name)) {
            return StrUtil.blankToDefault(datePart, null);
        }
        if (StrUtil.isBlank(datePart)) {
            return name;
        }
        return name + "：" + datePart;
    }

    private Map<Long, CourseSessionDO> getSessionMap(Collection<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return Collections.emptyMap();
        }
        return courseSessionMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(CourseSessionDO::getId, Function.identity(), (a, b) -> a));
    }

    private Map<Long, CourseDO> getCourseMap(Collection<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return Collections.emptyMap();
        }
        return courseMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(CourseDO::getId, Function.identity(), (a, b) -> a));
    }

    private Map<Long, GrouponRecordDO> getGrouponMap(Collection<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return Collections.emptyMap();
        }
        return grouponRecordMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(GrouponRecordDO::getId, Function.identity(), (a, b) -> a));
    }

}
