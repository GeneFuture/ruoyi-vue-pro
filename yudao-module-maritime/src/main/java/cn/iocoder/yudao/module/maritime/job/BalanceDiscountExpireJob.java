package cn.iocoder.yudao.module.maritime.job;

import cn.iocoder.yudao.framework.quartz.core.handler.JobHandler;
import cn.iocoder.yudao.framework.tenant.core.job.TenantJob;
import cn.iocoder.yudao.module.maritime.service.balanceDiscount.BalanceDiscountService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 尾款优惠过期任务
 *
 * 扫描已过有效期的尾款优惠，恢复原尾款并通知学员。
 * 在后台「基础设施 → 定时任务」配置 Cron，建议每 10 分钟执行一次：0 0/10 * * * ?
 *
 * @author Gene Ye
 */
@Slf4j
@Component
public class BalanceDiscountExpireJob implements JobHandler {

    @Resource
    private BalanceDiscountService balanceDiscountService;

    @TenantJob
    @Override
    public String execute(String param) throws Exception {
        int count = balanceDiscountService.expireDiscounts();
        log.info("[BalanceDiscountExpireJob] 处理过期尾款优惠 {} 条", count);
        return "处理过期尾款优惠：" + count + " 条";
    }

}
