package com.itxinfei.callcenter.aster.service.billing;

import com.itxinfei.callcenter.aster.constants.BudgetStatusEnum;
import com.itxinfei.callcenter.aster.dbs.entity.billing.CallBudgetDO;
import com.itxinfei.callcenter.aster.pojo.vo.billing.BillingBudgetVO;

import java.util.Optional;

/**
 * 月度预算（B3）。
 *
 * @author itxinfei（心飞为你飞）
 */
public interface IBudgetService {

    /**
     * 取指定租户某月预算；没有配置返回空（未设上限不拦）。
     */
    Optional<CallBudgetDO> find(String tenantCode, String month);

    /**
     * 已花费金额（分）：按当月账单汇总。服务异常返回 -1，调用方按「不拦」处理。
     */
    long spentAmountFen(String tenantCode, String month);

    /**
     * 预算状态：正常 / 预警 / 耗尽停呼。读不到数据一律返回 {@link BudgetStatusEnum#OK}（fail-open，见枚举注释）。
     */
    BudgetStatusEnum evaluate(String tenantCode, String month);

    /**
     * 是否应停止发起外呼：达 100% 且预算行允许停呼。任何异常都不拦（fail-open）。
     */
    boolean shouldStop(String tenantCode, String month);

    /**
     * 月度预算视图：预算、已花费、占用百分比与状态，供管理端报表直接展示。
     */
    BillingBudgetVO overview(String tenantCode, String month);

    /**
     * 保存（新增或更新）某月预算：按「租户+月份」唯一，重复提交覆盖。
     */
    boolean save(CallBudgetDO budget);

    /**
     * 单独切换「达 100% 是否停呼」开关。
     */
    boolean changeStopEnabled(String month, Boolean stopEnabled);
}
