package cn.iocoder.yudao.module.maritime.controller.admin.courseCategory.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理后台 - 课程分类精简信息 Response VO")
@Data
public class CourseCategorySimpleRespVO {

    @Schema(description = "分类编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private Long id;

    @Schema(description = "分类名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "适任培训")
    private String name;

    @Schema(description = "上级分类编号，0 表示顶级分类", requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    private Long parentId;

    @Schema(description = "显示排序", requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    private Integer sort;

}
