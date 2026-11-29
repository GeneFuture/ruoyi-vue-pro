package cn.iocoder.yudao.module.maritime.dal.dataobject.course;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * 课程分类 DO
 *
 * 树形结构，parentId = 0 表示顶级分类
 */
@TableName("maritime_course_category")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CourseCategoryDO extends BaseDO {

    /**
     * 顶级分类的父编号
     */
    public static final Long PARENT_ID_ROOT = 0L;

    @TableId
    private Long id;

    /**
     * 分类名称
     */
    private String name;

    /**
     * 上级分类编号，为 0 表示顶级分类
     *
     * 关联 {@link #id}
     */
    private Long parentId;

    /**
     * 显示排序（越小越靠前）
     */
    private Integer sort;

    /**
     * 状态（0停用 1启用）
     *
     * 枚举 {@link cn.iocoder.yudao.framework.common.enums.CommonStatusEnum}
     */
    private Integer status;

    private Long tenantId;

}
