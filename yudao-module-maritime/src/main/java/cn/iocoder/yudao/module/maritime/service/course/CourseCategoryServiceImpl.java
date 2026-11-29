package cn.iocoder.yudao.module.maritime.service.course;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.module.maritime.controller.admin.courseCategory.vo.CourseCategoryListReqVO;
import cn.iocoder.yudao.module.maritime.controller.admin.courseCategory.vo.CourseCategorySaveReqVO;
import cn.iocoder.yudao.module.maritime.convert.course.CourseCategoryConvert;
import cn.iocoder.yudao.module.maritime.dal.dataobject.course.CourseCategoryDO;
import cn.iocoder.yudao.module.maritime.dal.mysql.course.CourseCategoryMapper;
import cn.iocoder.yudao.module.maritime.dal.mysql.course.CourseMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.util.*;
import java.util.stream.Collectors;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.maritime.enums.ErrorCodeConstants.*;

/**
 * 课程分类 Service 实现类
 */
@Service
@Validated
@Slf4j
public class CourseCategoryServiceImpl implements CourseCategoryService {

    @Resource
    private CourseCategoryMapper courseCategoryMapper;

    @Resource
    private CourseMapper courseMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createCategory(CourseCategorySaveReqVO createReqVO) {
        if (createReqVO.getParentId() == null) {
            createReqVO.setParentId(CourseCategoryDO.PARENT_ID_ROOT);
        }
        // 校验父分类的有效性
        validateParentCategory(null, createReqVO.getParentId());
        // 校验同一父分类下名称的唯一性
        validateCategoryNameUnique(null, createReqVO.getParentId(), createReqVO.getName());

        CourseCategoryDO category = CourseCategoryConvert.INSTANCE.convert(createReqVO);
        courseCategoryMapper.insert(category);
        return category.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateCategory(CourseCategorySaveReqVO updateReqVO) {
        if (updateReqVO.getParentId() == null) {
            updateReqVO.setParentId(CourseCategoryDO.PARENT_ID_ROOT);
        }
        // 校验自己存在
        validateCategoryExists(updateReqVO.getId());
        // 校验父分类的有效性
        validateParentCategory(updateReqVO.getId(), updateReqVO.getParentId());
        // 校验同一父分类下名称的唯一性
        validateCategoryNameUnique(updateReqVO.getId(), updateReqVO.getParentId(), updateReqVO.getName());

        CourseCategoryDO updateObj = new CourseCategoryDO();
        CourseCategoryConvert.INSTANCE.update(updateReqVO, updateObj);
        courseCategoryMapper.updateById(updateObj);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCategory(Long id) {
        validateCategoryExists(id);
        // 存在子分类时不允许删除
        if (courseCategoryMapper.selectCountByParentId(id) > 0) {
            throw exception(COURSE_CATEGORY_EXISTS_CHILDREN);
        }
        // 分类下存在课程时不允许删除
        if (courseMapper.selectCountByCategoryId(id) > 0) {
            throw exception(COURSE_CATEGORY_EXISTS_COURSE);
        }
        courseCategoryMapper.deleteById(id);
    }

    @Override
    public CourseCategoryDO getCategory(Long id) {
        CourseCategoryDO category = courseCategoryMapper.selectById(id);
        if (category == null) {
            throw exception(COURSE_CATEGORY_NOT_EXISTS);
        }
        return category;
    }

    @Override
    public List<CourseCategoryDO> getCategoryList(CourseCategoryListReqVO reqVO) {
        List<CourseCategoryDO> list = courseCategoryMapper.selectList(reqVO);
        list.sort(CATEGORY_COMPARATOR);
        return list;
    }

    @Override
    public List<CourseCategoryDO> getEnabledCategoryList() {
        CourseCategoryListReqVO reqVO = new CourseCategoryListReqVO();
        reqVO.setStatus(CommonStatusEnum.ENABLE.getStatus());
        return getCategoryList(reqVO);
    }

    @Override
    public List<CourseCategoryDO> getCategoryList(Collection<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return Collections.emptyList();
        }
        return courseCategoryMapper.selectByIds(ids);
    }

    @Override
    public Map<Long, CourseCategoryDO> getCategoryMap(Collection<Long> ids) {
        List<CourseCategoryDO> list = getCategoryList(ids);
        if (CollUtil.isEmpty(list)) {
            return Collections.emptyMap();
        }
        return list.stream().collect(Collectors.toMap(CourseCategoryDO::getId, category -> category));
    }

    @Override
    public Set<Long> getSelfAndDescendantIds(Long id) {
        if (id == null) {
            return Collections.emptySet();
        }
        Set<Long> result = new HashSet<>();
        result.add(id);
        Collection<Long> parentIds = Collections.singleton(id);
        // 逐层向下查找，最多遍历 Short.MAX_VALUE 层，避免异常数据造成死循环
        for (int i = 0; i < Short.MAX_VALUE; i++) {
            List<CourseCategoryDO> children = courseCategoryMapper.selectListByParentId(parentIds);
            if (CollUtil.isEmpty(children)) {
                break;
            }
            children.forEach(child -> result.add(child.getId()));
            parentIds = children.stream().map(CourseCategoryDO::getId).collect(Collectors.toSet());
        }
        return result;
    }

    @Override
    public Set<Long> getCategoryIdsByName(String name) {
        if (StrUtil.isBlank(name)) {
            return Collections.emptySet();
        }
        List<CourseCategoryDO> categories = courseCategoryMapper.selectListByName(name);
        if (CollUtil.isEmpty(categories)) {
            return Collections.emptySet();
        }
        Set<Long> result = new HashSet<>();
        categories.forEach(category -> result.addAll(getSelfAndDescendantIds(category.getId())));
        return result;
    }

    @Override
    public void validateCategoryExists(Long id) {
        if (id == null) {
            return;
        }
        if (courseCategoryMapper.selectById(id) == null) {
            throw exception(COURSE_CATEGORY_NOT_EXISTS);
        }
    }

    private void validateParentCategory(Long id, Long parentId) {
        if (parentId == null || CourseCategoryDO.PARENT_ID_ROOT.equals(parentId)) {
            return;
        }
        // 1. 不能设置自己为父分类
        if (Objects.equals(id, parentId)) {
            throw exception(COURSE_CATEGORY_PARENT_ERROR);
        }
        // 2. 父分类必须存在
        CourseCategoryDO parentCategory = courseCategoryMapper.selectById(parentId);
        if (parentCategory == null) {
            throw exception(COURSE_CATEGORY_PARENT_NOT_EXISTS);
        }
        // 3. 新增时无需校验环路
        if (id == null) {
            return;
        }
        // 4. 校验父分类不能是自己的子分类，避免形成环路
        for (int i = 0; i < Short.MAX_VALUE; i++) {
            parentId = parentCategory.getParentId();
            if (Objects.equals(id, parentId)) {
                throw exception(COURSE_CATEGORY_PARENT_IS_CHILD);
            }
            if (parentId == null || CourseCategoryDO.PARENT_ID_ROOT.equals(parentId)) {
                break;
            }
            parentCategory = courseCategoryMapper.selectById(parentId);
            if (parentCategory == null) {
                break;
            }
        }
    }

    private void validateCategoryNameUnique(Long id, Long parentId, String name) {
        CourseCategoryDO category = courseCategoryMapper.selectByParentIdAndName(parentId, name);
        if (category == null) {
            return;
        }
        // 新增时，只要存在同名分类就报错；修改时，排除自身
        if (id == null || !Objects.equals(category.getId(), id)) {
            throw exception(COURSE_CATEGORY_NAME_DUPLICATE);
        }
    }

    /**
     * 分类排序：sort 升序，其次按 id 升序（sort 允许为空，空值排最后）
     */
    private static final Comparator<CourseCategoryDO> CATEGORY_COMPARATOR =
            Comparator.comparing(CourseCategoryDO::getSort, Comparator.nullsLast(Integer::compareTo))
                    .thenComparing(CourseCategoryDO::getId, Comparator.nullsLast(Long::compareTo));

}
