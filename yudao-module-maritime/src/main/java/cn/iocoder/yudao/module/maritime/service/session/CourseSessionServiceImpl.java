package cn.iocoder.yudao.module.maritime.service.session;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.maritime.controller.admin.session.vo.CourseSessionPageReqVO;
import cn.iocoder.yudao.module.maritime.controller.admin.session.vo.CourseSessionSaveReqVO;
import cn.iocoder.yudao.module.maritime.controller.app.session.vo.AppActiveGrouponVO;
import cn.iocoder.yudao.module.maritime.controller.app.session.vo.AppSessionDetailRespVO;
import cn.iocoder.yudao.module.maritime.controller.app.session.vo.AppSessionPageReqVO;
import cn.iocoder.yudao.module.maritime.controller.app.session.vo.AppSessionRespVO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.course.CourseCategoryDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.course.CourseDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.fee.OptionalFeeItem;
import cn.iocoder.yudao.module.maritime.dal.dataobject.feeTemplate.FeeTemplateDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.grouponRecord.GrouponRecordDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.session.CourseSessionDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.sessionFeeConfig.SessionFeeConfigDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.sessionVenue.SessionVenueDO;
import cn.iocoder.yudao.module.maritime.dal.mysql.course.CourseMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.grouponRecord.GrouponRecordMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.session.CourseSessionMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.sessionFeeConfig.SessionFeeConfigMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.sessionVenue.SessionVenueMapper;
import cn.iocoder.yudao.module.maritime.enums.CourseSessionTypeEnum;
import cn.iocoder.yudao.module.maritime.service.course.CourseCategoryService;
import cn.iocoder.yudao.module.maritime.service.feeTemplate.FeeTemplateService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.maritime.enums.ErrorCodeConstants.COURSE_NOT_EXISTS;
import static cn.iocoder.yudao.module.maritime.enums.ErrorCodeConstants.SESSION_NOT_EXISTS;

/**
 * 班期管理 Service 实现类
 */
@Slf4j
@Service
@Validated
public class CourseSessionServiceImpl implements CourseSessionService {

    /** 班期编号中的开班年月格式 */
    private static final DateTimeFormatter SESSION_CODE_MONTH_FORMATTER = DateTimeFormatter.ofPattern("yyyyMM");
    /** 班期编号序号位数 */
    private static final int SESSION_CODE_SEQ_WIDTH = 3;

    @Resource
    private CourseSessionMapper courseSessionMapper;

    @Resource
    private SessionFeeConfigMapper sessionFeeConfigMapper;

    @Resource
    private GrouponRecordMapper grouponRecordMapper;

    @Resource
    private FeeTemplateService feeTemplateService;

    @Resource
    private CourseMapper courseMapper;

    @Resource
    private CourseCategoryService courseCategoryService;

    @Resource
    private SessionVenueMapper sessionVenueMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createCourseSession(CourseSessionSaveReqVO createReqVO) {
        CourseSessionDO courseSession = BeanUtils.toBean(createReqVO, CourseSessionDO.class);
        // 班期类型：未传时按普通班期处理
        if (StrUtil.isBlank(courseSession.getSessionType())) {
            courseSession.setSessionType(CourseSessionTypeEnum.NORMAL.getType());
        }
        // 已报名人数为系统维护的缓存值，新建班期一律从 0 起，不采信前端传值
        courseSession.setEnrolledCount(0);
        // 班期编号由系统生成，不采信前端传值
        courseSession.setSessionCode(generateSessionCode(courseSession.getCourseId(),
                courseSession.getStartDate(), courseSession.getSessionType()));
        courseSessionMapper.insert(courseSession);

        // 费用配置：选择费用模板时快照复制模板内容；否则创建零值占位配置，运营后续在费用配置页面补充
        SessionFeeConfigDO feeConfig = buildFeeConfig(createReqVO.getFeeTemplateId(), courseSession.getId());
        sessionFeeConfigMapper.insert(feeConfig);
        log.info("[createCourseSession] 班期 {} 已创建，费用配置来源：{}",
                courseSession.getId(), createReqVO.getFeeTemplateId() != null ? "模板快照" : "零值占位");

        // 学校信息不在这里创建：学校在班期表单的「学校信息」面板里从学校库选择，
        // 由该面板随表单一起保存（场地信息整体可选，与费用配置不同——后者因学费/定金 NOT NULL 必须有占位行）

        return courseSession.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateCourseSession(CourseSessionSaveReqVO updateReqVO) {
        validateCourseSessionExists(updateReqVO.getId());
        CourseSessionDO updateObj = BeanUtils.toBean(updateReqVO, CourseSessionDO.class);
        // 班期编号由系统生成，创建后不允许修改；显式置空，避免前端回传的值覆盖
        updateObj.setSessionCode(null);
        // 已报名人数由报名/取消流程维护，编辑班期时不能覆盖，否则会冲掉实时人数
        updateObj.setEnrolledCount(null);
        courseSessionMapper.updateById(updateObj);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCourseSession(Long id) {
        validateCourseSessionExists(id);
        courseSessionMapper.deleteById(id);
        // 级联软删除班期的附属配置，避免孤儿数据
        deleteFeeConfigsBySessionIds(List.of(id));
        deleteVenuesBySessionIds(List.of(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCourseSessionListByIds(List<Long> ids) {
        courseSessionMapper.deleteByIds(ids);
        // 级联软删除班期的附属配置，避免孤儿数据
        deleteFeeConfigsBySessionIds(ids);
        deleteVenuesBySessionIds(ids);
    }

    /** 级联软删除指定班期的费用配置 */
    private void deleteFeeConfigsBySessionIds(List<Long> sessionIds) {
        List<SessionFeeConfigDO> feeConfigs = sessionFeeConfigMapper.selectBySessionIds(sessionIds);
        if (feeConfigs.isEmpty()) {
            return;
        }
        sessionFeeConfigMapper.deleteByIds(
                feeConfigs.stream().map(SessionFeeConfigDO::getId).collect(Collectors.toList()));
    }

    /** 级联软删除指定班期的场地信息 */
    private void deleteVenuesBySessionIds(List<Long> sessionIds) {
        List<SessionVenueDO> venues = sessionVenueMapper.selectBySessionIds(sessionIds);
        if (venues.isEmpty()) {
            return;
        }
        sessionVenueMapper.deleteByIds(
                venues.stream().map(SessionVenueDO::getId).collect(Collectors.toList()));
    }

    /**
     * 生成班期编号：C{课程ID 36进制}-{开班年月}-{3位序号}，例如 C1-202610-001。
     *
     * 1. 课程ID 使用 36 进制编码，避免雪花ID过长导致 session_code(30) 超长；
     * 2. 按「课程 + 开班月份」分别编号，序号从 001 开始；
     * 3. 查询时包含已软删除的班期，编号一经使用不再复用，避免 (session_code, deleted) 唯一键在重复删除时冲突；
     * 4. 通过锁定课程行串行化同一课程的并发新增，避免生成相同序号。
     */
    private String generateSessionCode(Long courseId, LocalDate startDate, String sessionType) {
        // 合格证更新月班没有真实课程（course_id = 0），不锁课程行，使用 CU 前缀
        String prefix;
        if (CourseSessionTypeEnum.CERT_UPDATE.getType().equals(sessionType)
                || (courseId != null && courseId == 0L)) {
            prefix = "CU-" + startDate.format(SESSION_CODE_MONTH_FORMATTER) + "-";
        } else {
            // 课程不存在时直接报错，同时用行锁保证同一课程下的并发新增串行执行
            if (courseSessionMapper.lockCourseForUpdate(courseId) == null) {
                throw exception(COURSE_NOT_EXISTS);
            }
            String courseToken = Long.toString(courseId, 36).toUpperCase(Locale.ROOT);
            prefix = "C" + courseToken + "-" + startDate.format(SESSION_CODE_MONTH_FORMATTER) + "-";
        }
        int maxSeq = courseSessionMapper.selectCodesByPattern(prefix + "%").stream()
                .filter(code -> code != null && code.startsWith(prefix))
                .map(code -> code.substring(prefix.length()))
                .filter(suffix -> StrUtil.isNumeric(suffix) && suffix.length() <= 9)
                .mapToInt(Integer::parseInt)
                .max().orElse(0);
        return prefix + String.format(Locale.ROOT, "%0" + SESSION_CODE_SEQ_WIDTH + "d", maxSeq + 1);
    }

    /**
     * 构建班期的费用配置：
     * 传了费用模板则快照复制模板内容（模板后续修改不影响本班期）；
     * 未传则创建零值占位配置（学费/定金 NOT NULL 且无 DB 默认值），运营后续在费用配置页面补充。
     */
    private SessionFeeConfigDO buildFeeConfig(Long feeTemplateId, Long sessionId) {
        SessionFeeConfigDO feeConfig = new SessionFeeConfigDO();
        feeConfig.setSessionId(sessionId);
        if (feeTemplateId == null) {
            feeConfig.setTuitionAmount(BigDecimal.ZERO);
            feeConfig.setDepositAmount(BigDecimal.ZERO);
            return feeConfig;
        }
        FeeTemplateDO template = feeTemplateService.getEnabledFeeTemplate(feeTemplateId);
        feeConfig.setTuitionAmount(template.getTuitionAmount());
        feeConfig.setTuitionIncludesAccommodation(template.getTuitionIncludesAccommodation());
        feeConfig.setExtraFeeItems(template.getExtraFeeItems());
        feeConfig.setOptionalFeeItems(template.getOptionalFeeItems());
        feeConfig.setDepositAmount(template.getDepositAmount());
        feeConfig.setIsGrouponEnabled(template.getIsGrouponEnabled());
        feeConfig.setGrouponDiscountAmount(template.getGrouponDiscountAmount());
        feeConfig.setGrouponRequiredCount(template.getGrouponRequiredCount());
        feeConfig.setGrouponExpireHours(template.getGrouponExpireHours());
        feeConfig.setGrouponFailDiscountAmount(template.getGrouponFailDiscountAmount());
        feeConfig.setIsDepositRefundable(template.getIsDepositRefundable());
        feeConfig.setBalanceDueDaysBeforeStart(template.getBalanceDueDaysBeforeStart());
        feeConfig.setRefundPolicyText(template.getRefundPolicyText());
        return feeConfig;
    }

    @Override
    public CourseSessionDO getCourseSession(Long id) {
        CourseSessionDO session = courseSessionMapper.selectById(id);
        if (session != null) {
            fillCourseInfo(Collections.singletonList(session));
        }
        return session;
    }

    @Override
    public PageResult<CourseSessionDO> getCourseSessionPage(CourseSessionPageReqVO pageReqVO) {
        // 普通班期列表默认不混入合格证更新月班（后者有独立的管理页面）
        if (StrUtil.isBlank(pageReqVO.getSessionType())) {
            pageReqVO.setSessionType(CourseSessionTypeEnum.NORMAL.getType());
        }
        // 1. 按课程分类收窄课程范围（包含所有子分类）
        Collection<Long> courseIds = null;
        Collection<Long> categoryIds = resolveCategoryIds(pageReqVO.getCategoryId(), null);
        if (categoryIds != null) {
            courseIds = courseMapper.selectList(new LambdaQueryWrapperX<CourseDO>()
                            .in(CourseDO::getCategoryId, categoryIds))
                    .stream().map(CourseDO::getId).collect(Collectors.toSet());
            if (courseIds.isEmpty()) {
                return new PageResult<>(Collections.emptyList(), 0L);
            }
        }
        // 2. 分页查询，并批量填充课程名称与分类名称
        PageResult<CourseSessionDO> page = courseSessionMapper.selectPage(pageReqVO, courseIds);
        fillCourseInfo(page.getList());
        return page;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateCourseSessionStatus(Long id, String sessionStatus) {
        validateCourseSessionExists(id);
        CourseSessionDO updateObj = new CourseSessionDO();
        updateObj.setId(id);
        updateObj.setSessionStatus(sessionStatus);
        courseSessionMapper.updateById(updateObj);
    }

    @Override
    public AppSessionDetailRespVO getCourseSessionForApp(Long id) {
        CourseSessionDO session = courseSessionMapper.selectById(id);
        if (session == null
                || CourseSessionTypeEnum.CERT_UPDATE.getType().equals(session.getSessionType())) {
            throw exception(SESSION_NOT_EXISTS);
        }

        SessionFeeConfigDO feeConfig = sessionFeeConfigMapper.selectBySessionId(id);
        List<GrouponRecordDO> activeGroupons = grouponRecordMapper.selectActiveBySessionId(id);
        CourseDO course = courseMapper.selectById(session.getCourseId());
        SessionVenueDO venue = sessionVenueMapper.selectBySessionId(id);

        AppSessionDetailRespVO vo = BeanUtils.toBean(session, AppSessionDetailRespVO.class);
        int enrolled = session.getEnrolledCount() != null ? session.getEnrolledCount() : 0;
        vo.setRemainingCount(session.getMaxStudents() - enrolled);

        // 课程上下文与场地信息都是可选补充，缺失时保持为空即可，不影响班期本身可正常展示
        if (course != null) {
            String categoryName = getCategoryName(course.getCategoryId());
            vo.setCourseName(course.getName());
            vo.setCategoryId(course.getCategoryId());
            vo.setCategoryName(categoryName);
            // 兼容旧版小程序：certificateType 继续返回分类名称
            vo.setCertificateType(categoryName);
            vo.setCoverImage(course.getCoverImage());
            vo.setDescription(course.getDescription());
            vo.setEnrollmentConditionText(course.getEnrollmentConditionText());
        }
        if (venue != null) {
            vo.setVenue(BeanUtils.toBean(venue, AppSessionDetailRespVO.AppSessionVenueVO.class));
        }

        if (feeConfig != null) {
            vo.setTuitionAmount(feeConfig.getTuitionAmount());
            vo.setTuitionIncludesAccommodation(feeConfig.getTuitionIncludesAccommodation());
            vo.setExtraFeeItems(feeConfig.getExtraFeeItems());
            vo.setDepositAmount(feeConfig.getDepositAmount());
            vo.setIsGrouponEnabled(feeConfig.getIsGrouponEnabled());
            vo.setGrouponRequiredCount(feeConfig.getGrouponRequiredCount());
            vo.setRefundPolicyText(feeConfig.getRefundPolicyText());
            if (Boolean.TRUE.equals(feeConfig.getIsGrouponEnabled())) {
                vo.setGrouponDiscountAmount(feeConfig.getGrouponDiscountAmount());
            }
        }

        List<AppActiveGrouponVO> activeGrouponVOs = activeGroupons.stream().map(g -> {
            AppActiveGrouponVO gvo = new AppActiveGrouponVO();
            gvo.setId(g.getId());
            gvo.setInviteCode(g.getInviteCode());
            gvo.setCurrentCount(g.getCurrentCount());
            gvo.setRequiredCount(g.getRequiredCount());
            gvo.setRemainingCount(g.getRequiredCount() - g.getCurrentCount());
            gvo.setExpireTime(g.getExpireTime());
            return gvo;
        }).collect(Collectors.toList());
        vo.setActiveGroupons(activeGrouponVOs);

        return vo;
    }

    @Override
    public PageResult<AppSessionRespVO> getCourseSessionPageForApp(AppSessionPageReqVO reqVO) {
        // 1. 课程分类筛选（兼容旧版小程序按「证书类型」名称筛选）：先单表查课程，拿到 courseId 范围（避免 JOIN）
        Set<Long> filteredCourseIds = null;
        Collection<Long> categoryIds = resolveCategoryIds(reqVO.getCategoryId(), reqVO.getCertificateType());
        if (categoryIds != null && categoryIds.isEmpty()) {
            return new PageResult<>(Collections.emptyList(), 0L);
        }
        if (categoryIds != null) {
            filteredCourseIds = courseMapper.selectPublishedList().stream()
                    .filter(course -> course.getCategoryId() != null && categoryIds.contains(course.getCategoryId()))
                    .map(CourseDO::getId)
                    .collect(Collectors.toSet());
            if (filteredCourseIds.isEmpty()) {
                return new PageResult<>(Collections.emptyList(), 0L);
            }
        }

        // 1.1 证书筛选时，合格证更新月班没有 course_id，需要按证书项关联的课程判断是否命中
        Set<Long> matchedCertSessionIds = new HashSet<>();
        if (filteredCourseIds != null) {
            Set<Long> certCourseIdFilter = filteredCourseIds;
            List<CourseSessionDO> certSessions = courseSessionMapper.selectList(
                    new LambdaQueryWrapperX<CourseSessionDO>()
                            .eq(CourseSessionDO::getSessionType, CourseSessionTypeEnum.CERT_UPDATE.getType())
                            .eq(CourseSessionDO::getSessionStatus, "OPEN")
                            // 月班按整月招生：开始日期已过但尚未结束的月班仍可报名
                            .ge(CourseSessionDO::getEndDate, LocalDate.now()));
            if (CollUtil.isNotEmpty(certSessions)) {
                Map<Long, SessionFeeConfigDO> certFeeMap = sessionFeeConfigMapper.selectBySessionIds(
                                certSessions.stream().map(CourseSessionDO::getId).collect(Collectors.toSet()))
                        .stream().collect(Collectors.toMap(SessionFeeConfigDO::getSessionId,
                                Function.identity(), (a, b) -> a));
                certSessions.forEach(session -> {
                    SessionFeeConfigDO certFeeConfig = certFeeMap.get(session.getId());
                    if (certFeeConfig == null || CollUtil.isEmpty(certFeeConfig.getOptionalFeeItems())) {
                        return;
                    }
                    boolean matched = certFeeConfig.getOptionalFeeItems().stream().anyMatch(item ->
                            item.getCourseId() != null && certCourseIdFilter.contains(item.getCourseId()));
                    if (matched) {
                        matchedCertSessionIds.add(session.getId());
                    }
                });
            }
        }

        // 2. 城市筛选：城市在场地表上，先按城市查出班期 ID 范围（避免 JOIN）
        Set<Long> citySessionIds = null;
        if (StrUtil.isNotBlank(reqVO.getCity())) {
            citySessionIds = new HashSet<>(sessionVenueMapper.selectSessionIdsByCityLike(reqVO.getCity()));
            if (citySessionIds.isEmpty()) {
                return new PageResult<>(Collections.emptyList(), 0L);
            }
        }

        // 3. 分页查询招生中的班期：
        //    普通班期要求尚未开班（startDate >= today）；
        //    合格证更新月班按整月招生，只要求尚未结束（endDate >= today），
        //    否则 11/25~12/25 这类已开始几天的月班会被开班计划列表过滤掉。
        LocalDate today = LocalDate.now();
        YearMonth month = StrUtil.isBlank(reqVO.getMonth()) ? null : YearMonth.parse(reqVO.getMonth());
        LocalDate monthStart = month == null ? null : month.atDay(1);
        LocalDate monthEnd = month == null ? null : month.atEndOfMonth();
        LambdaQueryWrapperX<CourseSessionDO> wrapper = new LambdaQueryWrapperX<>();
        wrapper.eq(CourseSessionDO::getSessionStatus, "OPEN");
        wrapper.inIfPresent(CourseSessionDO::getId, citySessionIds);
        wrapper.and(type -> {
            // 普通班期：未开班；月份筛 startDate 所在月
            type.and(normal -> {
                normal.and(t -> t.eq(CourseSessionDO::getSessionType,
                                CourseSessionTypeEnum.NORMAL.getType())
                        .or().isNull(CourseSessionDO::getSessionType))
                        .ge(CourseSessionDO::getStartDate, today);
                if (monthStart != null) {
                    normal.between(CourseSessionDO::getStartDate, monthStart, monthEnd);
                }
            }).or(cert -> {
                // 合格证更新月班：月班未结束；月份按 [startDate, endDate] 与所选月份重叠
                cert.eq(CourseSessionDO::getSessionType, CourseSessionTypeEnum.CERT_UPDATE.getType())
                        .ge(CourseSessionDO::getEndDate, today);
                if (monthStart != null) {
                    cert.le(CourseSessionDO::getStartDate, monthEnd)
                            .ge(CourseSessionDO::getEndDate, monthStart);
                }
            });
        });
        if (filteredCourseIds != null) {
            Set<Long> courseIdFilter = filteredCourseIds;
            wrapper.and(w -> {
                // 普通班期：按课程过滤
                w.and(normal -> normal
                        .and(type -> type.eq(CourseSessionDO::getSessionType,
                                        CourseSessionTypeEnum.NORMAL.getType())
                                .or().isNull(CourseSessionDO::getSessionType))
                        .in(CourseSessionDO::getCourseId, courseIdFilter));
                // 合格证更新月班：按证书项关联的课程命中过滤
                if (!matchedCertSessionIds.isEmpty()) {
                    w.or(cert -> cert
                            .eq(CourseSessionDO::getSessionType, CourseSessionTypeEnum.CERT_UPDATE.getType())
                            .in(CourseSessionDO::getId, matchedCertSessionIds));
                }
            });
        }
        wrapper.orderByAsc(CourseSessionDO::getStartDate);
        wrapper.orderByDesc(CourseSessionDO::getId);
        PageResult<CourseSessionDO> page = courseSessionMapper.selectPage(reqVO, wrapper);
        if (CollUtil.isEmpty(page.getList())) {
            return new PageResult<>(Collections.emptyList(), page.getTotal());
        }

        // 4. 批量查课程、费用配置与场地，内存拼接
        Set<Long> courseIds = page.getList().stream().map(CourseSessionDO::getCourseId).collect(Collectors.toSet());
        Map<Long, CourseDO> courseMap = courseMapper.selectBatchIds(courseIds).stream()
                .collect(Collectors.toMap(CourseDO::getId, Function.identity()));
        fillCategoryName(courseMap.values());
        Set<Long> sessionIds = page.getList().stream().map(CourseSessionDO::getId).collect(Collectors.toSet());
        Map<Long, SessionFeeConfigDO> feeMap = sessionFeeConfigMapper.selectBySessionIds(sessionIds).stream()
                .collect(Collectors.toMap(SessionFeeConfigDO::getSessionId, Function.identity(), (a, b) -> a));
        Map<Long, SessionVenueDO> venueMap = sessionVenueMapper.selectMapBySessionIds(sessionIds);

        // 5. 组装 VO
        List<AppSessionRespVO> voList = new ArrayList<>(page.getList().size());
        for (CourseSessionDO session : page.getList()) {
            AppSessionRespVO vo = BeanUtils.toBean(session, AppSessionRespVO.class);
            int enrolled = session.getEnrolledCount() != null ? session.getEnrolledCount() : 0;
            vo.setRemainingCount(session.getMaxStudents() - enrolled);

            CourseDO course = courseMap.get(session.getCourseId());
            if (course != null) {
                vo.setCourseName(course.getName());
                vo.setCategoryId(course.getCategoryId());
                vo.setCategoryName(course.getCategoryName());
                // 兼容旧版小程序：certificateType 继续返回分类名称
                vo.setCertificateType(course.getCategoryName());
                vo.setCoverImage(course.getCoverImage());
            }
            if (CourseSessionTypeEnum.CERT_UPDATE.getType().equals(session.getSessionType())) {
                // 合格证更新月班没有课程：标题用月班名称，价格展示可报证书的最低价格
                vo.setCourseName(StrUtil.blankToDefault(session.getSessionName(), "合格证更新"));
                vo.setCategoryName("合格证更新");
                vo.setCertificateType("合格证更新");
                SessionFeeConfigDO certFeeConfig = feeMap.get(session.getId());
                if (certFeeConfig != null && CollUtil.isNotEmpty(certFeeConfig.getOptionalFeeItems())) {
                    vo.setPriceFrom(certFeeConfig.getOptionalFeeItems().stream()
                            .filter(item -> !Boolean.FALSE.equals(item.getEnabled()))
                            .map(OptionalFeeItem::getAmount)
                            .filter(Objects::nonNull)
                            .min(BigDecimal::compareTo)
                            .orElse(null));
                }
            }
            // 城市取自场地（未选学校的班期没有场地，城市留空）
            SessionVenueDO venue = venueMap.get(session.getId());
            if (venue != null) {
                vo.setCity(venue.getCity());
            }
            SessionFeeConfigDO feeConfig = feeMap.get(session.getId());
            if (feeConfig != null) {
                vo.setTuitionAmount(feeConfig.getTuitionAmount());
                vo.setDepositAmount(feeConfig.getDepositAmount());
                vo.setIsGrouponEnabled(feeConfig.getIsGrouponEnabled());
                if (Boolean.TRUE.equals(feeConfig.getIsGrouponEnabled())) {
                    vo.setGrouponDiscountAmount(feeConfig.getGrouponDiscountAmount());
                }
            }
            voList.add(vo);
        }
        return new PageResult<>(voList, page.getTotal());
    }

    private void validateCourseSessionExists(Long id) {
        if (courseSessionMapper.selectById(id) == null) {
            throw exception(SESSION_NOT_EXISTS);
        }
    }

    /**
     * 解析课程分类筛选范围：优先按分类编号（含子分类），其次兼容旧版按「证书类型」名称
     *
     * @return 分类编号集合；返回 null 表示不限制分类
     */
    private Collection<Long> resolveCategoryIds(Long categoryId, String legacyCertificateType) {
        if (categoryId != null) {
            return courseCategoryService.getSelfAndDescendantIds(categoryId);
        }
        if (StrUtil.isNotBlank(legacyCertificateType)) {
            return courseCategoryService.getCategoryIdsByName(legacyCertificateType);
        }
        return null;
    }

    /**
     * 批量填充课程的分类名称（非数据库字段）
     */
    private void fillCategoryName(Collection<CourseDO> courses) {
        if (CollUtil.isEmpty(courses)) {
            return;
        }
        Set<Long> categoryIds = courses.stream()
                .map(CourseDO::getCategoryId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (categoryIds.isEmpty()) {
            return;
        }
        Map<Long, CourseCategoryDO> categoryMap = courseCategoryService.getCategoryMap(categoryIds);
        courses.forEach(course -> {
            CourseCategoryDO category = categoryMap.get(course.getCategoryId());
            if (category != null) {
                course.setCategoryName(category.getName());
            }
        });
    }

    private String getCategoryName(Long categoryId) {
        if (categoryId == null) {
            return null;
        }
        CourseCategoryDO category = courseCategoryService.getCategoryMap(
                Collections.singleton(categoryId)).get(categoryId);
        return category != null ? category.getName() : null;
    }

    /**
     * 批量填充班期的课程名称与课程分类名称（均为非数据库字段）
     */
    private void fillCourseInfo(Collection<CourseSessionDO> sessions) {
        if (CollUtil.isEmpty(sessions)) {
            return;
        }
        // 学校名称：场地表与班期 1:1，批量查询后回填
        Map<Long, SessionVenueDO> venueMap = sessionVenueMapper.selectMapBySessionIds(
                sessions.stream().map(CourseSessionDO::getId).collect(Collectors.toSet()));
        sessions.forEach(session -> {
            SessionVenueDO venue = venueMap.get(session.getId());
            if (venue != null) {
                session.setSchoolName(venue.getCampusName());
            }
        });

        Set<Long> courseIds = sessions.stream()
                .map(CourseSessionDO::getCourseId)
                .filter(courseId -> courseId != null && courseId > 0)
                .collect(Collectors.toSet());
        if (courseIds.isEmpty()) {
            return;
        }
        Map<Long, CourseDO> courseMap = courseMapper.selectBatchIds(courseIds).stream()
                .collect(Collectors.toMap(CourseDO::getId, Function.identity()));
        fillCategoryName(courseMap.values());
        sessions.forEach(session -> {
            CourseDO course = courseMap.get(session.getCourseId());
            if (course != null) {
                session.setCourseName(course.getName());
                session.setCategoryId(course.getCategoryId());
                session.setCategoryName(course.getCategoryName());
            }
        });
    }

}
