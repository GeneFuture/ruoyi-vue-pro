package cn.iocoder.yudao.module.maritime.convert.course;

import cn.iocoder.yudao.module.maritime.controller.admin.courseCategory.vo.CourseCategoryRespVO;
import cn.iocoder.yudao.module.maritime.controller.admin.courseCategory.vo.CourseCategorySaveReqVO;
import cn.iocoder.yudao.module.maritime.controller.admin.courseCategory.vo.CourseCategorySimpleRespVO;
import cn.iocoder.yudao.module.maritime.controller.app.course.vo.AppCourseCategoryRespVO;
import cn.iocoder.yudao.module.maritime.dal.dataobject.course.CourseCategoryDO;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface CourseCategoryConvert {

    CourseCategoryConvert INSTANCE = Mappers.getMapper(CourseCategoryConvert.class);

    CourseCategoryDO convert(CourseCategorySaveReqVO reqVO);

    void update(CourseCategorySaveReqVO reqVO, @MappingTarget CourseCategoryDO category);

    CourseCategoryRespVO convert(CourseCategoryDO category);

    List<CourseCategoryRespVO> convertList(List<CourseCategoryDO> list);

    List<CourseCategorySimpleRespVO> convertSimpleList(List<CourseCategoryDO> list);

    List<AppCourseCategoryRespVO> convertAppList(List<CourseCategoryDO> list);

}
