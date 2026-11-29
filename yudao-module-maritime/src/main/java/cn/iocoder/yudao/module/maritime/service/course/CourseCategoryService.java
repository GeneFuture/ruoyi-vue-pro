package cn.iocoder.yudao.module.maritime.service.course;

import cn.iocoder.yudao.module.maritime.controller.admin.courseCategory.vo.CourseCategoryListReqVO;
import cn.iocoder.yudao.module.maritime.controller.admin.courseCategory.vo.CourseCategorySaveReqVO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.course.CourseCategoryDO;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 课程分类 Service 接口
 */
public interface CourseCategoryService {

    /**
     * 创建课程分类
     *
     * @param createReqVO 创建信息
     * @return 分类编号
     */
    Long createCategory(CourseCategorySaveReqVO createReqVO);

    /**
     * 更新课程分类
     *
     * @param updateReqVO 更新信息
     */
    void updateCategory(CourseCategorySaveReqVO updateReqVO);

    /**
     * 删除课程分类
     *
     * @param id 编号
     */
    void deleteCategory(Long id);

    /**
     * 获得课程分类，不存在则抛出异常
     *
     * @param id 编号
     * @return 课程分类
     */
    CourseCategoryDO getCategory(Long id);

    /**
     * 获得课程分类列表
     *
     * @param reqVO 查询条件
     * @return 分类列表（按 sort 升序）
     */
    List<CourseCategoryDO> getCategoryList(CourseCategoryListReqVO reqVO);

    /**
     * 获得启用的课程分类列表
     *
     * @return 启用的分类列表（按 sort 升序）
     */
    List<CourseCategoryDO> getEnabledCategoryList();

    /**
     * 获得指定编号的分类列表
     *
     * @param ids 编号集合
     * @return 分类列表
     */
    List<CourseCategoryDO> getCategoryList(Collection<Long> ids);

    /**
     * 获得分类编号与分类的映射
     *
     * @param ids 编号集合
     * @return 分类映射
     */
    Map<Long, CourseCategoryDO> getCategoryMap(Collection<Long> ids);

    /**
     * 获得分类自身及所有下级分类的编号
     *
     * @param id 分类编号
     * @return 分类编号集合（包含自身；编号为空时返回空集合）
     */
    Set<Long> getSelfAndDescendantIds(Long id);

    /**
     * 按分类名称（兼容旧「证书类型」筛选）获得分类自身及所有下级分类的编号
     *
     * @param name 分类名称
     * @return 分类编号集合
     */
    Set<Long> getCategoryIdsByName(String name);

    /**
     * 校验分类是否存在，不存在则抛出异常
     *
     * @param id 分类编号
     */
    void validateCategoryExists(Long id);

}
