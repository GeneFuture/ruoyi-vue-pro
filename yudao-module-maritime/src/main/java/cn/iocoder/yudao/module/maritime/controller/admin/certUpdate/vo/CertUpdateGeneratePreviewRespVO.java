package cn.iocoder.yudao.module.maritime.controller.admin.certUpdate.vo;

import cn.iocoder.yudao.module.maritime.dal.dataobject.fee.OptionalFeeItem;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Schema(description = "管理后台 - 合格证更新日期生成预览 Response VO")
@Data
public class CertUpdateGeneratePreviewRespVO {

    @Schema(description = "按证书分组的日期")
    private List<OptionalFeeItem> items;

    @Schema(description = "生成日期总数")
    private Integer totalCount;

}
