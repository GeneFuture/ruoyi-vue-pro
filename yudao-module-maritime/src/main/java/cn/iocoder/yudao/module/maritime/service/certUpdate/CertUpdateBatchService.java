package cn.iocoder.yudao.module.maritime.service.certUpdate;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.maritime.controller.admin.certUpdate.vo.*;
import cn.iocoder.yudao.module.maritime.controller.app.certUpdate.vo.AppCertUpdateBatchRespVO;
import cn.iocoder.yudao.module.maritime.controller.app.certUpdate.vo.AppCertUpdateSessionRespVO;

import java.util.List;

/**
 * 合格证更新月班 Service
 */
public interface CertUpdateBatchService {

    /**
     * 获得月班分页
     */
    PageResult<CertUpdateBatchRespVO> getBatchPage(CertUpdateBatchPageReqVO reqVO);

    /**
     * 获得月班详情
     */
    CertUpdateBatchRespVO getBatch(Long id);

    /**
     * 创建月班
     *
     * @return 班期ID
     */
    Long createBatch(CertUpdateBatchSaveReqVO reqVO);

    /**
     * 更新月班
     */
    void updateBatch(CertUpdateBatchSaveReqVO reqVO);

    /**
     * 关闭月班（停止新报名，不影响已生成订单）
     */
    void closeBatch(Long id);

    /**
     * 按规则生成日期预览（不落库）
     */
    CertUpdateGeneratePreviewRespVO generatePreview(CertUpdateGeneratePreviewReqVO reqVO);

    /**
     * 复制上一月
     *
     * @return 新月班ID
     */
    Long copyBatch(CertUpdateBatchCopyReqVO reqVO);

    /**
     * 每个日期已选/已支付人数
     */
    List<CertUpdateDateStatsRespVO> getDateStats(Long id);

    // ========== 小程序端 ==========

    /**
     * 可报名的月班列表（用于切换批次）
     */
    List<AppCertUpdateBatchRespVO> getOpenBatchesForApp();

    /**
     * 当前可报名的月班
     */
    AppCertUpdateSessionRespVO getCurrentSessionForApp();

    /**
     * 指定月班详情
     */
    AppCertUpdateSessionRespVO getSessionForApp(Long id);

}
