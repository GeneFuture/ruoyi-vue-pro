package cn.iocoder.yudao.module.maritime.controller.app.enrollment.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

@Schema(description = "小程序 - 创建报名 Request VO")
@Data
public class AppEnrollmentCreateReqVO {

    @Schema(description = "班期ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotNull(message = "班期ID不能为空")
    private Long sessionId;

    @Schema(description = "真实姓名", requiredMode = Schema.RequiredMode.REQUIRED, example = "张三")
    @NotBlank(message = "真实姓名不能为空")
    @Size(max = 50, message = "姓名不能超过50个字符")
    private String realName;

    @Schema(description = "身份证号", requiredMode = Schema.RequiredMode.REQUIRED, example = "110101199001011234")
    @NotBlank(message = "身份证号不能为空")
    @Pattern(regexp = "^[1-9]\\d{5}(18|19|20)\\d{2}(0[1-9]|1[0-2])(0[1-9]|[12]\\d|3[01])\\d{3}[0-9Xx]$",
             message = "身份证号格式不正确")
    private String idCard;

    @Schema(description = "手机号", requiredMode = Schema.RequiredMode.REQUIRED, example = "13800138000")
    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    @Schema(description = "是否参与拼团", example = "false")
    private Boolean joinGroupon;

    @Schema(description = "拼团邀请码（joinGroupon=true 且加入已有拼团时传入，新建拼团时留空）", example = "GRP-ABCD1234")
    private String grouponInviteCode;

    @Schema(description = "合格证更新选中的证书/日期；普通报名不传")
    private List<SelectedFee> selectedFees;

    @Schema(description = "合格证更新选中的证书/日期")
    @Data
    public static class SelectedFee {

        @Schema(description = "证书代号", requiredMode = Schema.RequiredMode.REQUIRED, example = "Z01")
        @NotBlank(message = "证书代号不能为空")
        private String code;

        @Schema(description = "上课日期", requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-11-26")
        @NotNull(message = "上课日期不能为空")
        private LocalDate date;

        @Schema(description = "结束日期（2 天课程使用，如 Z01 周四+周五；单日课程不传）", example = "2026-11-27")
        private LocalDate endDate;

        @Schema(description = "时段（AM/PM/ALL）", requiredMode = Schema.RequiredMode.REQUIRED, example = "ALL")
        @NotBlank(message = "时段不能为空")
        private String period;

    }

}
