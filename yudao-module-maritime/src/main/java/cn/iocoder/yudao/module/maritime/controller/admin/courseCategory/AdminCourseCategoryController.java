package cn.iocoder.yudao.module.maritime.controller.admin.courseCategory;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.maritime.controller.admin.courseCategory.vo.CourseCategoryListReqVO;
import cn.iocoder.yudao.module.maritime.controller.admin.courseCategory.vo.CourseCategoryRespVO;
import cn.iocoder.yudao.module.maritime.controller.admin.courseCategory.vo.CourseCategorySaveReqVO;
import cn.iocoder.yudao.module.maritime.controller.admin.courseCategory.vo.CourseCategorySimpleRespVO;
import cn.iocoder.yudao.module.maritime.convert.course.CourseCategoryConvert;
import cn.iocoder.yudao.module.maritime.dal.dataobject.course.CourseCategoryDO;
import cn.iocoder.yudao.module.maritime.service.course.CourseCategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 课程分类")
@RestController
@RequestMapping("/maritime/course-category")
@Validated
public class AdminCourseCategoryController {

    @Resource
    private CourseCategoryService courseCategoryService;

    @PostMapping("/create")
    @Operation(summary = "创建课程分类")
    @PreAuthorize("@ss.hasPermission('maritime:course-category:create')")
    public CommonResult<Long> createCategory(@Valid @RequestBody CourseCategorySaveReqVO createReqVO) {
        return success(courseCategoryService.createCategory(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新课程分类")
    @PreAuthorize("@ss.hasPermission('maritime:course-category:update')")
    public CommonResult<Boolean> updateCategory(@Valid @RequestBody CourseCategorySaveReqVO updateReqVO) {
        courseCategoryService.updateCategory(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除课程分类")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('maritime:course-category:delete')")
    public CommonResult<Boolean> deleteCategory(@RequestParam("id") Long id) {
        courseCategoryService.deleteCategory(id);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得课程分类")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('maritime:course-category:query')")
    public CommonResult<CourseCategoryRespVO> getCategory(@RequestParam("id") Long id) {
        CourseCategoryDO category = courseCategoryService.getCategory(id);
        return success(CourseCategoryConvert.INSTANCE.convert(category));
    }

    @GetMapping("/list")
    @Operation(summary = "获得课程分类列表")
    @PreAuthorize("@ss.hasPermission('maritime:course-category:query')")
    public CommonResult<List<CourseCategoryRespVO>> getCategoryList(@Valid CourseCategoryListReqVO reqVO) {
        List<CourseCategoryDO> list = courseCategoryService.getCategoryList(reqVO);
        return success(CourseCategoryConvert.INSTANCE.convertList(list));
    }

    @GetMapping(value = {"/list-all-simple", "/simple-list"})
    @Operation(summary = "获得课程分类精简信息列表", description = "只包含启用的分类，主要用于前端的下拉选项")
    public CommonResult<List<CourseCategorySimpleRespVO>> getSimpleCategoryList() {
        List<CourseCategoryDO> list = courseCategoryService.getEnabledCategoryList();
        return success(CourseCategoryConvert.INSTANCE.convertSimpleList(list));
    }

}
