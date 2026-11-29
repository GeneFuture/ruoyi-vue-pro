package cn.iocoder.yudao.module.maritime.controller.app.course;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import jakarta.annotation.security.PermitAll;
import cn.iocoder.yudao.module.maritime.controller.app.course.vo.AppCourseCategoryRespVO;
import cn.iocoder.yudao.module.maritime.convert.course.CourseCategoryConvert;
import cn.iocoder.yudao.module.maritime.service.course.CourseCategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

@Tag(name = "用户 APP - 课程分类")
@RestController
@RequestMapping("/maritime/course-category")
@Validated
public class AppCourseCategoryController {

    @Resource
    private CourseCategoryService courseCategoryService;

    @GetMapping("/simple-list")
    @Operation(summary = "获得课程分类精简列表", description = "只包含启用的分类，供小程序筛选使用")
    @PermitAll
    public CommonResult<List<AppCourseCategoryRespVO>> getSimpleCategoryList() {
        return success(CourseCategoryConvert.INSTANCE.convertAppList(
                courseCategoryService.getEnabledCategoryList()));
    }

}
