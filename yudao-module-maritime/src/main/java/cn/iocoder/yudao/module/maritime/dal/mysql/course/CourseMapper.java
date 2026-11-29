package cn.iocoder.yudao.module.maritime.dal.mysql.course;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.maritime.controller.admin.course.vo.CoursePageReqVO;
import cn.iocoder.yudao.module.maritime.controller.app.course.vo.AppCoursePageReqVO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.course.CourseDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.Collection;
import java.util.List;

@Mapper
public interface CourseMapper extends BaseMapperX<CourseDO> {

    /**
     * 管理端课程分页
     *
     * @param reqVO       查询条件
     * @param categoryIds 分类范围（含子分类）；为空表示不限
     */
    default PageResult<CourseDO> selectPage(CoursePageReqVO reqVO, Collection<Long> categoryIds) {
        LambdaQueryWrapperX<CourseDO> wrapper = new LambdaQueryWrapperX<CourseDO>()
                .likeIfPresent(CourseDO::getName, reqVO.getName())
                .eqIfPresent(CourseDO::getStatus, reqVO.getStatus())
                .betweenIfPresent(CourseDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(CourseDO::getSortOrder)
                .orderByDesc(CourseDO::getId);
        if (categoryIds != null) {
            wrapper.in(CourseDO::getCategoryId, categoryIds);
        }
        return selectPage(reqVO, wrapper);
    }

    /**
     * 小程序端课程分页：仅上架（status=1），支持课程名称模糊搜索、课程分类筛选，可按 courseIds 限定范围
     *
     * @param reqVO       查询条件
     * @param courseIds   课程范围（按城市/月份等班期条件收窄）；为空表示不限
     * @param categoryIds 分类范围（含子分类）；为空表示不限
     */
    default PageResult<CourseDO> selectPageForApp(AppCoursePageReqVO reqVO,
                                                   Collection<Long> courseIds,
                                                   Collection<Long> categoryIds) {
        LambdaQueryWrapperX<CourseDO> wrapper = new LambdaQueryWrapperX<CourseDO>()
                .eq(CourseDO::getStatus, 1)
                .likeIfPresent(CourseDO::getName, reqVO.getKeyword())
                .orderByDesc(CourseDO::getSortOrder)
                .orderByDesc(CourseDO::getId);
        if (courseIds != null) {
            wrapper.in(CourseDO::getId, courseIds);
        }
        if (categoryIds != null) {
            wrapper.in(CourseDO::getCategoryId, categoryIds);
        }
        return selectPage(reqVO, wrapper);
    }

    default Long selectCountByCategoryId(Long categoryId) {
        return selectCount(CourseDO::getCategoryId, categoryId);
    }

    /** 查询已上架课程列表（status=1 表示上架，0 表示下架） */
    default List<CourseDO> selectPublishedList() {
        return selectList(new LambdaQueryWrapperX<CourseDO>()
                .eq(CourseDO::getStatus, 1)
                .orderByDesc(CourseDO::getSortOrder)
                .orderByDesc(CourseDO::getId));
    }

}
