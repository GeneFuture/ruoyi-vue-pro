package cn.iocoder.yudao.module.maritime.controller.admin.enrollment.vo;

import cn.idev.excel.annotation.ExcelProperty;
import cn.idev.excel.annotation.write.style.ColumnWidth;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 管理后台 - 报名记录 Excel 导出 VO
 *
 * 仅包含导出需要的列：身份证号不脱敏；不导出拼团信息和尾款截止日期。
 */
@Data
public class EnrollmentExcelVO {

    @ExcelProperty("报名单号")
    private String enrollmentNo;

    @ExcelProperty("班期编号")
    private String sessionCode;

    @ExcelProperty("班级名称")
    private String sessionName;

    @ExcelProperty("课程名称")
    private String courseName;

    @ExcelProperty("开班日期")
    private LocalDate sessionStartDate;

    @ExcelProperty("所选课程及日期")
    @ColumnWidth(50)
    private String selectedCourseDates;

    @ExcelProperty("真实姓名")
    private String realName;

    @ExcelProperty("性别")
    private String gender;

    @ExcelProperty("身份证号")
    private String idCard;

    @ExcelProperty("手机号")
    private String phone;

    @ExcelProperty("应缴总金额（元）")
    private BigDecimal totalAmount;

    @ExcelProperty("定金金额（元）")
    private BigDecimal depositAmountSnapshot;

    @ExcelProperty("尾款金额（元）")
    private BigDecimal balanceAmount;

    @ExcelProperty("尾款优惠（元）")
    private BigDecimal balanceDiscountAmount;

    @ExcelProperty("已支付金额（元）")
    private BigDecimal paidAmount;

    @ExcelProperty("报名状态")
    private String enrollmentStatus;

    @ExcelProperty("取消原因")
    private String cancelReason;

    @ExcelProperty("创建时间")
    private LocalDateTime createTime;

}
