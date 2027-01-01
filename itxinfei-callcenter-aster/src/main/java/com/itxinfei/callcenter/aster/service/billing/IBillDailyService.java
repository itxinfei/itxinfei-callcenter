package com.itxinfei.callcenter.aster.service.billing;

import com.itxinfei.callcenter.aster.dbs.entity.billing.CallBillDailyDO;
import com.itxinfei.callcenter.platform.rsp.Pg;

import java.time.LocalDate;
import java.util.List;

/**
 * 日终账单（B2）。
 *
 * @author itxinfei（心飞为你飞）
 */
public interface IBillDailyService {

    /**
     * 汇总某一天的呼出通话，按「租户 + 线路」维度聚合成账单行。
     * <p>只读聚合，不落库；跨租户执行（调度器在无线程上下文环境）。</p>
     */
    List<CallBillDailyDO> aggregate(LocalDate date);

    /**
     * 幂等落库：按 (租户, 日期, 维度, 对象) 唯一键覆盖更新，可重复执行。
     *
     * @return 实际写入/更新的行数
     */
    int saveAll(List<CallBillDailyDO> rows);

    /**
     * 分页查某月账单（当前租户口径，管理端展示用）。
     */
    Pg<CallBillDailyDO> page(String month);

    /**
     * 当月已花费金额（分）：报表与预算视图共用；读失败返回 -1。
     */
    long sumAmountFen(String month);

    /**
     * 重算某一天：先按日期物理删除已算行，再重新聚合并落库（费率调整后回补历史用）。
     *
     * @return 新写入的行数；日期为空返回 0
     */
    int rebuild(LocalDate date);
}
