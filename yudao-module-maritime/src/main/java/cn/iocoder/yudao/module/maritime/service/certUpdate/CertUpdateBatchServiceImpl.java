package cn.iocoder.yudao.module.maritime.service.certUpdate;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.maritime.controller.admin.certUpdate.vo.*;
import cn.iocoder.yudao.module.maritime.controller.admin.sessionVenue.vo.SessionVenueSaveReqVO;
import cn.iocoder.yudao.module.maritime.controller.app.certUpdate.vo.AppCertUpdateBatchRespVO;
import cn.iocoder.yudao.module.maritime.controller.app.certUpdate.vo.AppCertUpdateSessionRespVO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.course.CourseCategoryDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.course.CourseDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.enrollment.EnrollmentDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.fee.OptionalFeeDateOption;
import cn.iocoder.yudao.module.maritime.dal.dataobject.fee.OptionalFeeItem;
import cn.iocoder.yudao.module.maritime.dal.dataobject.fee.SelectedOptionalFee;
import cn.iocoder.yudao.module.maritime.dal.dataobject.session.CourseSessionDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.sessionFeeConfig.SessionFeeConfigDO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.sessionVenue.SessionVenueDO;
import cn.iocoder.yudao.module.maritime.dal.mysql.course.CourseMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.enrollment.EnrollmentMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.session.CourseSessionMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.sessionFeeConfig.SessionFeeConfigMapper;
import cn.iocoder.yudao.module.maritime.enums.CertUpdateDateStatusEnum;
import cn.iocoder.yudao.module.maritime.enums.CertUpdatePeriodEnum;
import cn.iocoder.yudao.module.maritime.enums.CourseSessionTypeEnum;
import cn.iocoder.yudao.module.maritime.enums.EnrollmentStatusEnum;
import cn.iocoder.yudao.module.maritime.service.course.CourseCategoryService;
import cn.iocoder.yudao.module.maritime.service.sessionVenue.SessionVenueService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.maritime.enums.ErrorCodeConstants.*;

/**
 * 合格证更新月班 Service 实现类
 */
@Slf4j
@Service
@Validated
public class CertUpdateBatchServiceImpl implements CertUpdateBatchService {

    private static final String CERT_UPDATE = CourseSessionTypeEnum.CERT_UPDATE.getType();
    private static final String SESSION_OPEN = "OPEN";
    private static final String SESSION_DRAFT = "DRAFT";
    private static final String SESSION_CANCELLED = "CANCELLED";

    private static final DateTimeFormatter MONTH_FORMATTER = DateTimeFormatter.ofPattern("yyyyMM");
    private static final int CODE_SEQ_WIDTH = 3;
    private static final String CODE_PREFIX = "CU-";

    @Resource
    private CourseSessionMapper courseSessionMapper;

    @Resource
    private SessionFeeConfigMapper sessionFeeConfigMapper;

    @Resource
    private CourseMapper courseMapper;

    @Resource
    private CourseCategoryService courseCategoryService;

    @Resource
    private EnrollmentMapper enrollmentMapper;

    @Resource
    private SessionVenueService sessionVenueService;

    // ==================== 管理后台 ====================

    @Override
    public PageResult<CertUpdateBatchRespVO> getBatchPage(CertUpdateBatchPageReqVO reqVO) {
        PageResult<CourseSessionDO> page = courseSessionMapper.selectPage(reqVO,
                new LambdaQueryWrapperX<CourseSessionDO>()
                        .eq(CourseSessionDO::getSessionType, CERT_UPDATE)
                        .likeIfPresent(CourseSessionDO::getSessionName, reqVO.getName())
                        .eqIfPresent(CourseSessionDO::getSessionStatus, reqVO.getSessionStatus())
                        .betweenIfPresent(CourseSessionDO::getStartDate, reqVO.getStartDate())
                        .betweenIfPresent(CourseSessionDO::getCreateTime, reqVO.getCreateTime())
                        .orderByDesc(CourseSessionDO::getId));
        if (page.getList().isEmpty()) {
            return new PageResult<>(Collections.emptyList(), page.getTotal());
        }
        Map<Long, SessionFeeConfigDO> feeMap = getFeeConfigMap(
                page.getList().stream().map(CourseSessionDO::getId).collect(Collectors.toList()));
        List<CertUpdateBatchRespVO> list = page.getList().stream()
                .map(session -> buildBatchResp(session, feeMap.get(session.getId())))
                .collect(Collectors.toList());
        return new PageResult<>(list, page.getTotal());
    }

    @Override
    public CertUpdateBatchRespVO getBatch(Long id) {
        CourseSessionDO session = validateBatchExists(id);
        CertUpdateBatchRespVO respVO = buildBatchResp(session, sessionFeeConfigMapper.selectBySessionId(id));
        SessionVenueDO venue = sessionVenueService.getSessionVenueBySessionId(id);
        if (venue != null) {
            respVO.setVenue(BeanUtils.toBean(venue, CertUpdateVenueVO.class));
        }
        return respVO;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createBatch(CertUpdateBatchSaveReqVO reqVO) {
        List<OptionalFeeItem> items = validateAndNormalize(reqVO);

        CourseSessionDO session = new CourseSessionDO();
        session.setCourseId(0L);
        session.setSessionType(CERT_UPDATE);
        session.setSessionName(reqVO.getSessionName());
        session.setDurationDays((int) ChronoUnit.DAYS.between(reqVO.getStartDate(), reqVO.getEndDate()) + 1);
        session.setStartDate(reqVO.getStartDate());
        session.setEndDate(reqVO.getEndDate());
        session.setEnrollmentDeadline(reqVO.getEndDate());
        session.setMaxStudents(reqVO.getMaxStudents());
        session.setEnrolledCount(0);
        session.setSessionStatus(reqVO.getSessionStatus());

        // 编号由系统生成；并发下唯一键冲突时重新生成，最多重试 3 次
        for (int i = 0; i < 3; i++) {
            session.setSessionCode(generateSessionCode(reqVO.getStartDate()));
            try {
                courseSessionMapper.insert(session);
                break;
            } catch (DuplicateKeyException ex) {
                if (i == 2) {
                    throw ex;
                }
                session.setId(null);
            }
        }

        SessionFeeConfigDO feeConfig = buildFeeConfig(session.getId(), items);
        feeConfig.setRefundPolicyText(reqVO.getRefundPolicyText());
        sessionFeeConfigMapper.insert(feeConfig);
        saveVenue(session.getId(), reqVO.getVenue());
        return session.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateBatch(CertUpdateBatchSaveReqVO reqVO) {
        CourseSessionDO session = validateBatchExists(reqVO.getId());
        checkVersion(session, reqVO.getUpdateTime());
        List<OptionalFeeItem> items = validateAndNormalize(reqVO);

        // 已有报名的日期不能改日期/时段、不能删除，只能关闭
        Set<String> usedKeys = loadUsedDateKeys(session.getId());
        Set<String> newKeys = flattenDateKeys(items);
        for (String key : usedKeys) {
            if (!newKeys.contains(key)) {
                throw exception(CERT_UPDATE_DATE_IN_USE);
            }
        }

        CourseSessionDO updateObj = new CourseSessionDO();
        updateObj.setId(session.getId());
        updateObj.setSessionName(reqVO.getSessionName());
        updateObj.setStartDate(reqVO.getStartDate());
        updateObj.setEndDate(reqVO.getEndDate());
        updateObj.setDurationDays((int) ChronoUnit.DAYS.between(reqVO.getStartDate(), reqVO.getEndDate()) + 1);
        updateObj.setEnrollmentDeadline(reqVO.getEndDate());
        updateObj.setMaxStudents(reqVO.getMaxStudents());
        updateObj.setSessionStatus(reqVO.getSessionStatus());
        courseSessionMapper.updateById(updateObj);

        SessionFeeConfigDO feeConfig = sessionFeeConfigMapper.selectBySessionId(session.getId());
        if (feeConfig == null) {
            feeConfig = buildFeeConfig(session.getId(), items);
            feeConfig.setRefundPolicyText(reqVO.getRefundPolicyText());
            sessionFeeConfigMapper.insert(feeConfig);
        } else {
            feeConfig.setTuitionAmount(BigDecimal.ZERO);
            feeConfig.setTuitionIncludesAccommodation(false);
            feeConfig.setExtraFeeItems(null);
            feeConfig.setOptionalFeeItems(items);
            feeConfig.setDepositAmount(BigDecimal.ZERO);
            feeConfig.setIsGrouponEnabled(false);
            feeConfig.setGrouponDiscountAmount(BigDecimal.ZERO);
            feeConfig.setGrouponRequiredCount(3);
            feeConfig.setGrouponExpireHours(24);
            feeConfig.setGrouponFailDiscountAmount(BigDecimal.ZERO);
            feeConfig.setIsDepositRefundable(false);
            feeConfig.setBalanceDueDaysBeforeStart(0);
            feeConfig.setRefundPolicyText(reqVO.getRefundPolicyText());
            sessionFeeConfigMapper.updateById(feeConfig);
        }
        saveVenue(session.getId(), reqVO.getVenue());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void closeBatch(Long id) {
        validateBatchExists(id);
        CourseSessionDO updateObj = new CourseSessionDO();
        updateObj.setId(id);
        updateObj.setSessionStatus(SESSION_CANCELLED);
        courseSessionMapper.updateById(updateObj);
    }

    @Override
    public CertUpdateGeneratePreviewRespVO generatePreview(CertUpdateGeneratePreviewReqVO reqVO) {
        if (reqVO.getStartDate().isAfter(reqVO.getEndDate())) {
            throw exception(CERT_UPDATE_ITEM_INVALID);
        }
        // 以当前表单的证书为基础，忽略其中已有的日期，按规则重新生成
        Map<String, OptionalFeeItem> itemMap = new LinkedHashMap<>();
        for (OptionalFeeItem item : reqVO.getItems()) {
            if (item == null || StrUtil.isBlank(item.getCode())) {
                throw exception(CERT_UPDATE_ITEM_INVALID);
            }
            if (itemMap.putIfAbsent(item.getCode(), OptionalFeeItem.builder()
                    .code(item.getCode())
                    .name(item.getName())
                    .amount(item.getAmount())
                    .courseId(item.getCourseId())
                    .enabled(item.getEnabled() == null || item.getEnabled())
                    .dateOptions(new ArrayList<>())
                    .build()) != null) {
                throw exception(CERT_UPDATE_ITEM_DUPLICATE);
            }
        }
        for (CertUpdateGeneratePreviewReqVO.Rule rule : reqVO.getRules()) {
            if (rule.getCode() == null || !itemMap.containsKey(rule.getCode())) {
                throw exception(CERT_UPDATE_ITEM_INVALID);
            }
            if (rule.getWeekday() == null || rule.getWeekday() < 1 || rule.getWeekday() > 7) {
                throw exception(CERT_UPDATE_ITEM_INVALID);
            }
            if (CertUpdatePeriodEnum.getByPeriod(rule.getPeriod()) == null) {
                throw exception(CERT_UPDATE_PERIOD_INVALID);
            }
        }
        Set<LocalDate> closedDates = reqVO.getClosedDates() == null ? Collections.emptySet()
                : new HashSet<>(reqVO.getClosedDates());
        Set<String> dateKeys = new HashSet<>();
        int total = 0;
        for (LocalDate date = reqVO.getStartDate(); !date.isAfter(reqVO.getEndDate()); date = date.plusDays(1)) {
            if (closedDates.contains(date)) {
                continue;
            }
            int weekday = date.getDayOfWeek().getValue();
            for (CertUpdateGeneratePreviewReqVO.Rule rule : reqVO.getRules()) {
                if (Boolean.FALSE.equals(rule.getEnabled()) || !Objects.equals(weekday, rule.getWeekday())) {
                    continue;
                }
                String key = rule.getCode() + "|" + date + "|" + rule.getPeriod();
                if (!dateKeys.add(key)) {
                    continue;
                }
                itemMap.get(rule.getCode()).getDateOptions().add(OptionalFeeDateOption.builder()
                        .date(date.toString()).period(rule.getPeriod())
                        .status(CertUpdateDateStatusEnum.OPEN.getStatus()).build());
                total++;
            }
        }
        List<OptionalFeeItem> items = new ArrayList<>(itemMap.values());
        items.forEach(item -> item.getDateOptions().sort(DATE_OPTION_COMPARATOR));
        CertUpdateGeneratePreviewRespVO respVO = new CertUpdateGeneratePreviewRespVO();
        respVO.setItems(items);
        respVO.setTotalCount(total);
        return respVO;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long copyBatch(CertUpdateBatchCopyReqVO reqVO) {
        CourseSessionDO source = validateBatchExists(reqVO.getSourceId());
        if (reqVO.getStartDate().isAfter(reqVO.getEndDate())) {
            throw exception(CERT_UPDATE_ITEM_INVALID);
        }
        SessionFeeConfigDO sourceFee = sessionFeeConfigMapper.selectBySessionId(source.getId());
        if (sourceFee == null || sourceFee.getOptionalFeeItems() == null
                || sourceFee.getOptionalFeeItems().isEmpty()) {
            throw exception(CERT_UPDATE_CONFIG_EMPTY);
        }

        List<OptionalFeeItem> copyItems = new ArrayList<>();
        Set<String> ruleKeys = new HashSet<>();
        List<CertUpdateGeneratePreviewReqVO.Rule> rules = new ArrayList<>();
        for (OptionalFeeItem item : sourceFee.getOptionalFeeItems()) {
            copyItems.add(OptionalFeeItem.builder()
                    .code(item.getCode())
                    .name(item.getName())
                    .amount(item.getAmount())
                    .courseId(item.getCourseId())
                    .enabled(item.getEnabled() == null || item.getEnabled())
                    .dateOptions(new ArrayList<>())
                    .build());
            if (item.getDateOptions() == null) {
                continue;
            }
            for (OptionalFeeDateOption option : item.getDateOptions()) {
                LocalDate optionDate = parseDate(option.getDate());
                if (optionDate == null || CertUpdatePeriodEnum.getByPeriod(option.getPeriod()) == null) {
                    continue;
                }
                int weekday = optionDate.getDayOfWeek().getValue();
                String key = item.getCode() + "|" + weekday + "|" + option.getPeriod();
                if (!ruleKeys.add(key)) {
                    continue;
                }
                CertUpdateGeneratePreviewReqVO.Rule rule = new CertUpdateGeneratePreviewReqVO.Rule();
                rule.setCode(item.getCode());
                rule.setWeekday(weekday);
                rule.setPeriod(option.getPeriod());
                rule.setEnabled(true);
                rules.add(rule);
            }
        }
        if (rules.isEmpty()) {
            throw exception(CERT_UPDATE_CONFIG_EMPTY);
        }

        CertUpdateGeneratePreviewReqVO previewReq = new CertUpdateGeneratePreviewReqVO();
        previewReq.setStartDate(reqVO.getStartDate());
        previewReq.setEndDate(reqVO.getEndDate());
        previewReq.setItems(copyItems);
        previewReq.setRules(rules);
        previewReq.setClosedDates(Collections.emptyList());
        CertUpdateGeneratePreviewRespVO preview = generatePreview(previewReq);

        CertUpdateBatchSaveReqVO saveReq = new CertUpdateBatchSaveReqVO();
        saveReq.setSessionName(StrUtil.blankToDefault(reqVO.getSessionName(),
                source.getSessionName() + "（复制）"));
        saveReq.setStartDate(reqVO.getStartDate());
        saveReq.setEndDate(reqVO.getEndDate());
        saveReq.setMaxStudents(source.getMaxStudents());
        saveReq.setSessionStatus(SESSION_DRAFT);
        saveReq.setItems(preview.getItems());
        saveReq.setRefundPolicyText(sourceFee.getRefundPolicyText());
        // 学校信息随之复制，新班期仍保存为独立快照，后续修改互不影响
        SessionVenueDO sourceVenue = sessionVenueService.getSessionVenueBySessionId(source.getId());
        if (sourceVenue != null) {
            saveReq.setVenue(BeanUtils.toBean(sourceVenue, CertUpdateVenueVO.class));
        }
        return createBatch(saveReq);
    }

    @Override
    public List<CertUpdateDateStatsRespVO> getDateStats(Long id) {
        validateBatchExists(id);
        Map<String, CertUpdateDateStatsRespVO> statsMap = new LinkedHashMap<>();
        List<EnrollmentDO> enrollments = enrollmentMapper.selectListBySessionIdForExport(id);
        for (EnrollmentDO enrollment : enrollments) {
            if (enrollment.getSelectedOptionalFees() == null) {
                continue;
            }
            boolean paid = EnrollmentStatusEnum.PAID_OFF.getStatus().equals(enrollment.getEnrollmentStatus())
                    || EnrollmentStatusEnum.COMPLETED.getStatus().equals(enrollment.getEnrollmentStatus());
            for (SelectedOptionalFee fee : enrollment.getSelectedOptionalFees()) {
                LocalDate feeDate = parseDate(fee.getDate());
                if (feeDate == null || StrUtil.isBlank(fee.getCode())) {
                    continue;
                }
                addDateStat(statsMap, fee, feeDate, paid);
                // 2 天课程（如 Z01 周四+周五）：第二天也要计入人数
                LocalDate endDate = parseDate(fee.getEndDate());
                if (endDate != null) {
                    addDateStat(statsMap, fee, endDate, paid);
                }
            }
        }
        List<CertUpdateDateStatsRespVO> result = new ArrayList<>(statsMap.values());
        result.sort(Comparator.comparing(CertUpdateDateStatsRespVO::getDate)
                .thenComparing(CertUpdateDateStatsRespVO::getPeriod)
                .thenComparing(CertUpdateDateStatsRespVO::getCode));
        return result;
    }

    private void addDateStat(Map<String, CertUpdateDateStatsRespVO> statsMap,
            SelectedOptionalFee fee, LocalDate date, boolean paid) {
        String key = fee.getCode() + "|" + date + "|" + fee.getPeriod();
        CertUpdateDateStatsRespVO stats = statsMap.computeIfAbsent(key, k -> {
            CertUpdateDateStatsRespVO vo = new CertUpdateDateStatsRespVO();
            vo.setCode(fee.getCode());
            vo.setName(fee.getName());
            vo.setDate(date);
            vo.setPeriod(fee.getPeriod());
            vo.setSelectedCount(0);
            vo.setPaidCount(0);
            return vo;
        });
        stats.setSelectedCount(stats.getSelectedCount() + 1);
        if (paid) {
            stats.setPaidCount(stats.getPaidCount() + 1);
        }
    }

    // ==================== 小程序端 ====================

    @Override
    public List<AppCertUpdateBatchRespVO> getOpenBatchesForApp() {
        List<CourseSessionDO> sessions = listOpenBatches();
        return sessions.stream().map(session -> {
            AppCertUpdateBatchRespVO vo = new AppCertUpdateBatchRespVO();
            vo.setId(session.getId());
            vo.setTitle(session.getSessionName());
            vo.setStartDate(session.getStartDate());
            vo.setEndDate(session.getEndDate());
            vo.setRemainingCount(remainingCount(session));
            return vo;
        }).collect(Collectors.toList());
    }

    @Override
    public AppCertUpdateSessionRespVO getCurrentSessionForApp() {
        List<CourseSessionDO> sessions = listOpenBatches();
        if (sessions.isEmpty()) {
            throw exception(CERT_UPDATE_SESSION_NOT_EXISTS);
        }
        LocalDate today = LocalDate.now();
        CourseSessionDO current = sessions.stream()
                .filter(session -> !today.isBefore(session.getStartDate()) && !today.isAfter(session.getEndDate()))
                .findFirst()
                .orElse(sessions.get(0));
        return buildSessionResp(current);
    }

    @Override
    public AppCertUpdateSessionRespVO getSessionForApp(Long id) {
        CourseSessionDO session = validateBatchExists(id);
        if (!SESSION_OPEN.equals(session.getSessionStatus())
                || session.getEndDate().isBefore(LocalDate.now())) {
            throw exception(CERT_UPDATE_SESSION_NOT_EXISTS);
        }
        return buildSessionResp(session);
    }

    // ==================== 私有方法 ====================

    private static final Comparator<OptionalFeeDateOption> DATE_OPTION_COMPARATOR =
            Comparator.comparing(OptionalFeeDateOption::getDate)
                    .thenComparing(OptionalFeeDateOption::getPeriod);

    private List<CourseSessionDO> listOpenBatches() {
        return courseSessionMapper.selectList(new LambdaQueryWrapperX<CourseSessionDO>()
                .eq(CourseSessionDO::getSessionType, CERT_UPDATE)
                .eq(CourseSessionDO::getSessionStatus, SESSION_OPEN)
                .ge(CourseSessionDO::getEndDate, LocalDate.now())
                .orderByAsc(CourseSessionDO::getStartDate));
    }

    private CourseSessionDO validateBatchExists(Long id) {
        CourseSessionDO session = courseSessionMapper.selectById(id);
        if (session == null || !CERT_UPDATE.equals(session.getSessionType())) {
            throw exception(CERT_UPDATE_SESSION_NOT_EXISTS);
        }
        return session;
    }

    private void checkVersion(CourseSessionDO session, java.time.LocalDateTime requestUpdateTime) {
        if (requestUpdateTime == null || session.getUpdateTime() == null) {
            return;
        }
        if (!session.getUpdateTime().truncatedTo(ChronoUnit.SECONDS)
                .equals(requestUpdateTime.truncatedTo(ChronoUnit.SECONDS))) {
            throw exception(CERT_UPDATE_VERSION_CONFLICT);
        }
    }

    private List<OptionalFeeItem> validateAndNormalize(CertUpdateBatchSaveReqVO reqVO) {
        if (reqVO.getStartDate() == null || reqVO.getEndDate() == null
                || reqVO.getStartDate().isAfter(reqVO.getEndDate())) {
            throw exception(CERT_UPDATE_ITEM_INVALID);
        }
        if (!SESSION_DRAFT.equals(reqVO.getSessionStatus()) && !SESSION_OPEN.equals(reqVO.getSessionStatus())) {
            throw exception(CERT_UPDATE_ITEM_INVALID);
        }
        List<OptionalFeeItem> items = new ArrayList<>();
        Set<String> codes = new HashSet<>();
        Set<String> dateKeys = new HashSet<>();
        for (OptionalFeeItem item : reqVO.getItems()) {
            if (item == null || StrUtil.isBlank(item.getCode()) || StrUtil.isBlank(item.getName())
                    || item.getAmount() == null || item.getAmount().compareTo(BigDecimal.ZERO) < 0) {
                throw exception(CERT_UPDATE_ITEM_INVALID);
            }
            if (!codes.add(item.getCode())) {
                throw exception(CERT_UPDATE_ITEM_DUPLICATE);
            }
            CourseDO course = item.getCourseId() == null ? null : courseMapper.selectById(item.getCourseId());
            if (course == null) {
                throw exception(CERT_UPDATE_COURSE_INVALID);
            }
            OptionalFeeItem normalized = OptionalFeeItem.builder()
                    .code(item.getCode())
                    .name(item.getName())
                    .amount(item.getAmount())
                    .courseId(item.getCourseId())
                    .enabled(item.getEnabled() == null || item.getEnabled())
                    .dateOptions(new ArrayList<>())
                    .build();
            if (item.getDateOptions() != null) {
                for (OptionalFeeDateOption option : item.getDateOptions()) {
                    if (option == null) {
                        continue;
                    }
                    LocalDate optionDate = parseDate(option.getDate());
                    if (optionDate == null) {
                        throw exception(CERT_UPDATE_ITEM_INVALID);
                    }
                    if (optionDate.isBefore(reqVO.getStartDate())
                            || optionDate.isAfter(reqVO.getEndDate())) {
                        throw exception(CERT_UPDATE_ITEM_INVALID);
                    }
                    if (CertUpdatePeriodEnum.getByPeriod(option.getPeriod()) == null) {
                        throw exception(CERT_UPDATE_PERIOD_INVALID);
                    }
                    String status = StrUtil.blankToDefault(option.getStatus(),
                            CertUpdateDateStatusEnum.OPEN.getStatus());
                    if (CertUpdateDateStatusEnum.getByStatus(status) == null) {
                        throw exception(CERT_UPDATE_ITEM_INVALID);
                    }
                    String key = item.getCode() + "|" + optionDate + "|" + option.getPeriod();
                    if (!dateKeys.add(key)) {
                        throw exception(CERT_UPDATE_DATE_DUPLICATE);
                    }
                    normalized.getDateOptions().add(OptionalFeeDateOption.builder()
                            .date(optionDate.toString())
                            .period(option.getPeriod())
                            .status(status)
                            .build());
                }
            }
            normalized.getDateOptions().sort(DATE_OPTION_COMPARATOR);
            items.add(normalized);
        }
        return items;
    }

    private SessionFeeConfigDO buildFeeConfig(Long sessionId, List<OptionalFeeItem> items) {
        SessionFeeConfigDO feeConfig = new SessionFeeConfigDO();
        feeConfig.setSessionId(sessionId);
        feeConfig.setTuitionAmount(BigDecimal.ZERO);
        feeConfig.setTuitionIncludesAccommodation(false);
        feeConfig.setExtraFeeItems(null);
        feeConfig.setOptionalFeeItems(items);
        feeConfig.setDepositAmount(BigDecimal.ZERO);
        feeConfig.setIsGrouponEnabled(false);
        feeConfig.setGrouponDiscountAmount(BigDecimal.ZERO);
        feeConfig.setGrouponRequiredCount(3);
        feeConfig.setGrouponExpireHours(24);
        feeConfig.setGrouponFailDiscountAmount(BigDecimal.ZERO);
        feeConfig.setIsDepositRefundable(false);
        feeConfig.setBalanceDueDaysBeforeStart(0);
        return feeConfig;
    }

    /**
     * 保存月班的学校信息：与普通班期共用 maritime_session_venue（按 sessionId 1:1）。
     * venue 不传表示本次不配置，保留原值；面板整体清空时会把已有内容覆盖为空。
     */
    private void saveVenue(Long sessionId, CertUpdateVenueVO venue) {
        if (venue == null) {
            return;
        }
        SessionVenueSaveReqVO saveReqVO = BeanUtils.toBean(venue, SessionVenueSaveReqVO.class);
        saveReqVO.setSessionId(sessionId);
        sessionVenueService.saveSessionVenue(saveReqVO);
    }

    private String generateSessionCode(LocalDate startDate) {
        String prefix = CODE_PREFIX + startDate.format(MONTH_FORMATTER) + "-";
        int maxSeq = courseSessionMapper.selectCodesByPattern(prefix + "%").stream()
                .filter(code -> code != null && code.startsWith(prefix))
                .map(code -> code.substring(prefix.length()))
                .filter(suffix -> StrUtil.isNumeric(suffix) && suffix.length() <= 9)
                .mapToInt(Integer::parseInt)
                .max().orElse(0);
        return prefix + String.format(Locale.ROOT, "%0" + CODE_SEQ_WIDTH + "d", maxSeq + 1);
    }

    private Set<String> loadUsedDateKeys(Long sessionId) {
        Set<String> keys = new HashSet<>();
        for (EnrollmentDO enrollment : enrollmentMapper.selectListBySessionIdForExport(sessionId)) {
            if (enrollment.getSelectedOptionalFees() == null) {
                continue;
            }
            for (SelectedOptionalFee fee : enrollment.getSelectedOptionalFees()) {
                if (StrUtil.isNotBlank(fee.getDate()) && StrUtil.isNotBlank(fee.getCode())
                        && StrUtil.isNotBlank(fee.getPeriod())) {
                    keys.add(fee.getCode() + "|" + fee.getDate() + "|" + fee.getPeriod());
                    // 2 天课程的第二天也视为已使用，避免后台删除日期
                    if (StrUtil.isNotBlank(fee.getEndDate())) {
                        keys.add(fee.getCode() + "|" + fee.getEndDate() + "|" + fee.getPeriod());
                    }
                }
            }
        }
        return keys;
    }

    private Set<String> flattenDateKeys(List<OptionalFeeItem> items) {
        Set<String> keys = new HashSet<>();
        for (OptionalFeeItem item : items) {
            if (item.getDateOptions() == null) {
                continue;
            }
            for (OptionalFeeDateOption option : item.getDateOptions()) {
                keys.add(item.getCode() + "|" + option.getDate() + "|" + option.getPeriod());
            }
        }
        return keys;
    }

    private Map<Long, SessionFeeConfigDO> getFeeConfigMap(List<Long> sessionIds) {
        if (sessionIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return sessionFeeConfigMapper.selectBySessionIds(sessionIds).stream()
                .collect(Collectors.toMap(SessionFeeConfigDO::getSessionId, f -> f, (a, b) -> a));
    }

    private CertUpdateBatchRespVO buildBatchResp(CourseSessionDO session, SessionFeeConfigDO feeConfig) {
        CertUpdateBatchRespVO vo = BeanUtils.toBean(session, CertUpdateBatchRespVO.class);
        vo.setRemainingCount(remainingCount(session));
        vo.setItems(feeConfig != null && feeConfig.getOptionalFeeItems() != null
                ? feeConfig.getOptionalFeeItems() : Collections.emptyList());
        vo.setRefundPolicyText(feeConfig != null ? feeConfig.getRefundPolicyText() : null);
        return vo;
    }

    private int remainingCount(CourseSessionDO session) {
        int enrolled = session.getEnrolledCount() == null ? 0 : session.getEnrolledCount();
        int max = session.getMaxStudents() == null ? 0 : session.getMaxStudents();
        return Math.max(0, max - enrolled);
    }

    /**
     * 解析 JSON 里的 YYYY-MM-DD 日期；格式不合法时返回 null，由调用方决定跳过还是报错。
     */
    private LocalDate parseDate(String value) {
        if (StrUtil.isBlank(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (Exception e) {
            return null;
        }
    }

    private AppCertUpdateSessionRespVO buildSessionResp(CourseSessionDO session) {
        SessionFeeConfigDO feeConfig = sessionFeeConfigMapper.selectBySessionId(session.getId());
        AppCertUpdateSessionRespVO vo = new AppCertUpdateSessionRespVO();
        vo.setId(session.getId());
        vo.setTitle(session.getSessionName());
        vo.setStartDate(session.getStartDate());
        vo.setEndDate(session.getEndDate());
        vo.setRemainingCount(remainingCount(session));

        List<AppCertUpdateSessionRespVO.Item> items = new ArrayList<>();
        Map<Long, CourseDO> courseMap = loadCourseMap(feeConfig);
        if (feeConfig != null && feeConfig.getOptionalFeeItems() != null) {
            LocalDate today = LocalDate.now();
            for (OptionalFeeItem item : feeConfig.getOptionalFeeItems()) {
                if (Boolean.FALSE.equals(item.getEnabled()) || item.getDateOptions() == null) {
                    continue;
                }
                List<AppCertUpdateSessionRespVO.DateOption> options = item.getDateOptions().stream()
                        .filter(option -> {
                            LocalDate optionDate = parseDate(option.getDate());
                            return optionDate != null && !optionDate.isBefore(today);
                        })
                        .filter(option -> option.getStatus() == null
                                || CertUpdateDateStatusEnum.OPEN.getStatus().equals(option.getStatus()))
                        .sorted(DATE_OPTION_COMPARATOR)
                        .map(option -> {
                            AppCertUpdateSessionRespVO.DateOption dateOption =
                                    new AppCertUpdateSessionRespVO.DateOption();
                            dateOption.setDate(parseDate(option.getDate()));
                            dateOption.setPeriod(option.getPeriod());
                            return dateOption;
                        })
                        .collect(Collectors.toList());
                if (options.isEmpty()) {
                    continue;
                }
                AppCertUpdateSessionRespVO.Item voItem = new AppCertUpdateSessionRespVO.Item();
                voItem.setCode(item.getCode());
                voItem.setName(item.getName());
                voItem.setAmount(item.getAmount());
                voItem.setCourseId(item.getCourseId());
                CourseDO course = courseMap.get(item.getCourseId());
                if (course != null) {
                    AppCertUpdateSessionRespVO.CourseInfo courseInfo =
                            BeanUtils.toBean(course, AppCertUpdateSessionRespVO.CourseInfo.class);
                    // 兼容旧版小程序：certificateType 继续返回分类名称
                    courseInfo.setCertificateType(course.getCategoryName());
                    voItem.setCourse(courseInfo);
                }
                voItem.setDateOptions(options);
                items.add(voItem);
            }
        }
        vo.setItems(items);
        vo.setRefundPolicyText(feeConfig != null ? feeConfig.getRefundPolicyText() : null);
        SessionVenueDO venue = sessionVenueService.getSessionVenueBySessionId(session.getId());
        if (venue != null) {
            vo.setVenue(BeanUtils.toBean(venue, AppCertUpdateSessionRespVO.Venue.class));
        }
        return vo;
    }

    /** 批量加载证书项关联的课程，避免逐项查库 */
    private Map<Long, CourseDO> loadCourseMap(SessionFeeConfigDO feeConfig) {
        if (feeConfig == null || feeConfig.getOptionalFeeItems() == null) {
            return Collections.emptyMap();
        }
        Set<Long> courseIds = feeConfig.getOptionalFeeItems().stream()
                .map(OptionalFeeItem::getCourseId)
                .filter(id -> id != null && id > 0)
                .collect(Collectors.toSet());
        if (courseIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, CourseDO> courseMap = courseMapper.selectBatchIds(courseIds).stream()
                .collect(Collectors.toMap(CourseDO::getId, Function.identity()));
        // 批量填充分类名称，供证书项的课程信息展示
        Set<Long> categoryIds = courseMap.values().stream()
                .map(CourseDO::getCategoryId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, CourseCategoryDO> categoryMap = courseCategoryService.getCategoryMap(categoryIds);
        courseMap.values().forEach(course -> {
            CourseCategoryDO category = categoryMap.get(course.getCategoryId());
            if (category != null) {
                course.setCategoryName(category.getName());
            }
        });
        return courseMap;
    }

}
