package cn.iocoder.yudao.module.maritime.controller.admin.courseCategory.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理后台 - 课程分类列表 Request VO")
@Data
public class CourseCategoryListReqVO {

    @Schema(description = "分类名称，模糊匹配", example = "适任")
    private String name;

    @Schema(description = "状态（0停用 1启用）", example = "1")
    private Integer status;

}
