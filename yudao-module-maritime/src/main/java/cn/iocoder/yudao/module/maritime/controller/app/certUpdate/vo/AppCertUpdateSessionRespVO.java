package cn.iocoder.yudao.module.maritime.controller.app.certUpdate.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Schema(description = "小程序 - 合格证更新月班详情 Response VO")
@Data
public class AppCertUpdateSessionRespVO {

    @Schema(description = "月班ID", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long id;

    @Schema(description = "月班名称", requiredMode = Schema.RequiredMode.REQUIRED)
    private String title;

    @Schema(description = "开始日期", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDate startDate;

    @Schema(description = "结束日期", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDate endDate;

    @Schema(description = "剩余报名单数", requiredMode = Schema.RequiredMode.REQUIRED)
    private Integer remainingCount;

    @Schema(description = "证书项目")
    private List<Item> items;

    @Schema(description = "退费说明")
    private String refundPolicyText;

    @Schema(description = "学校信息（名称/地址/坐标/概况/住宿/教学），未配置时为 null")
    private Venue venue;

    @Data
    public static class Venue {

        @Schema(description = "学校名称", example = "青岛船员培训基地")
        private String campusName;

        @Schema(description = "省", example = "山东省")
        private String province;

        @Schema(description = "市", example = "青岛市")
        private String city;

        @Schema(description = "区 / 县", example = "市北区")
        private String district;

        @Schema(description = "详细地址（省市区之后的部分），小程序端拼上省市区展示", example = "某某路 1 号")
        private String address;

        @Schema(description = "纬度（-90 ~ 90），与 longitude 同时有值才可导航")
        private BigDecimal latitude;

        @Schema(description = "经度（-180 ~ 180），与 latitude 同时有值才可导航")
        private BigDecimal longitude;

        @Schema(description = "咨询电话")
        private String contactPhone;

        @Schema(description = "学校概况（富文本HTML）")
        private String campusIntro;

        @Schema(description = "住宿条件（富文本HTML，可空）")
        private String accommodationIntro;

        @Schema(description = "教学条件（富文本HTML）")
        private String classroomIntro;

    }

    @Data
    public static class Item {

        @Schema(description = "证书代号", example = "Z01")
        private String code;

        @Schema(description = "证书名称", example = "基本安全更新")
        private String name;

        @Schema(description = "金额（元）", example = "400")
        private BigDecimal amount;

        @Schema(description = "关联课程ID")
        private Long courseId;

        @Schema(description = "关联课程信息（封面/简介/报名条件）")
        private CourseInfo course;

        @Schema(description = "可报名日期")
        private List<DateOption> dateOptions;

    }

    @Data
    public static class CourseInfo {

        @Schema(description = "课程ID")
        private Long id;

        @Schema(description = "课程名称", example = "基本安全更新（Z01）")
        private String name;

        @Schema(description = "课程分类编号")
        private Long categoryId;

        @Schema(description = "课程分类名称")
        private String categoryName;

        @Schema(description = "证书类型（兼容旧版小程序，等同分类名称）", example = "STCW更新", deprecated = true)
        private String certificateType;

        @Schema(description = "课程封面图")
        private String coverImage;

        @Schema(description = "课程介绍（富文本HTML）")
        private String description;

        @Schema(description = "报名条件（分行纯文本）")
        private String enrollmentConditionText;

    }

    @Data
    public static class DateOption {

        @Schema(description = "上课日期", example = "2026-11-26")
        private LocalDate date;

        @Schema(description = "时段（AM/PM）", example = "AM")
        private String period;

    }

}
