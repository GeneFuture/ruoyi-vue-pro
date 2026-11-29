package cn.iocoder.yudao.module.maritime.dal.mysql.course;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.module.maritime.controller.admin.courseCategory.vo.CourseCategoryListReqVO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.course.CourseCategoryDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.Collection;
import java.util.List;

@Mapper
public interface CourseCategoryMapper extends BaseMapperX<CourseCategoryDO> {

    default List<CourseCategoryDO> selectList(CourseCategoryListReqVO reqVO) {
        return selectList(new LambdaQueryWrapperX<CourseCategoryDO>()
                .likeIfPresent(CourseCategoryDO::getName, reqVO.getName())
                .eqIfPresent(CourseCategoryDO::getStatus, reqVO.getStatus()));
    }

    default CourseCategoryDO selectByParentIdAndName(Long parentId, String name) {
        return selectOne(CourseCategoryDO::getParentId, parentId, CourseCategoryDO::getName, name);
    }

    default Long selectCountByParentId(Long parentId) {
        return selectCount(CourseCategoryDO::getParentId, parentId);
    }

    default List<CourseCategoryDO> selectListByParentId(Collection<Long> parentIds) {
        return selectList(CourseCategoryDO::getParentId, parentIds);
    }

    default List<CourseCategoryDO> selectListByName(String name) {
        return selectList(CourseCategoryDO::getName, name);
    }

}
