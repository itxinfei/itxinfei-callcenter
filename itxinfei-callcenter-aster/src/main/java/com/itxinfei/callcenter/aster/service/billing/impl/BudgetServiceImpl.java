package com.itxinfei.callcenter.aster.service.billing.impl;

import com.itxinfei.callcenter.aster.constants.BudgetStatusEnum;
import com.itxinfei.callcenter.aster.dbs.dao.billing.CallBillDailyDao;
import com.itxinfei.callcenter.aster.dbs.dao.billing.CallBudgetDao;
import com.itxinfei.callcenter.aster.dbs.entity.billing.CallBillDailyDO;
import com.itxinfei.callcenter.aster.dbs.entity.billing.CallBudgetDO;
import com.itxinfei.callcenter.aster.pojo.vo.billing.BillingBudgetVO;
import com.itxinfei.callcenter.aster.service.billing.IBudgetService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantBroker;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantConstant;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantContextHolder;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.util.Fc;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;

/**
 * 月度预算实现。
 *
 * <p>全部查询显式带 {@code tenant_code} 并跑在 {@link TenantBroker#noneAs} 里，
 * 使守卫（无 HTTP 上下文）与调度两类调用方口径一致。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BudgetServiceImpl implements IBudgetService {

    private final CallBudgetDao callBudgetDao;
    private final CallBillDailyDao callBillDailyDao;

    @Override
    public Optional<CallBudgetDO> find(String tenantCode, String month) {
        if (Fc.isBlank(tenantCode) || !isMonth(month)) {
            return Optional.empty();
        }
        return TenantBroker.noneAs(() -> Optional.ofNullable(callBudgetDao.getOne(Wrappers.getQueryWrapper()
                .eq(CallBudgetDO::getTenantCode, tenantCode)
                .eq(CallBudgetDO::getMonth, month))));
    }

    @Override
    public long spentAmountFen(String tenantCode, String month) {
        if (Fc.isBlank(tenantCode) || !isMonth(month)) {
            return -1L;
        }
        try {
            YearMonth ym = YearMonth.parse(month);
            LocalDate first = ym.atDay(1);
            LocalDate last = ym.atEndOfMonth();
            List<CallBillDailyDO> rows = TenantBroker.noneAs(() -> callBillDailyDao.list(Wrappers.getQueryWrapper()
                    .select(CallBillDailyDO::getAmountFen)
                    .eq(CallBillDailyDO::getTenantCode, tenantCode)
                    .ge(CallBillDailyDO::getBillDate, first)
                    .le(CallBillDailyDO::getBillDate, last)));
            return rows.stream()
                    .mapToLong(row -> row.getAmountFen() == null ? 0L : row.getAmountFen())
                    .sum();
        } catch (Exception e) {
            log.error("[预算] 汇总当月花费失败，按不拦处理：tenant={}, month={}", tenantCode, month, e);
            return -1L;
        }
    }

    @Override
    public BudgetStatusEnum evaluate(String tenantCode, String month) {
        Optional<CallBudgetDO> budget = find(tenantCode, month);
        if (budget.isEmpty()) {
            return BudgetStatusEnum.OK;
        }
        CallBudgetDO row = budget.get();
        long budgetFen = row.getBudgetFen() == null ? 0L : row.getBudgetFen();
        if (budgetFen <= 0L) {
            return BudgetStatusEnum.OK;
        }
        long spent = spentAmountFen(tenantCode, month);
        if (spent < 0L) {
            // 账单读不到：fail-open，避免记账故障直接停掉整租户外呼
            return BudgetStatusEnum.OK;
        }
        int warnPercent = row.getWarnPercent() == null || row.getWarnPercent() <= 0
                ? 80 : row.getWarnPercent();
        long warnFen = budgetFen * warnPercent / 100L;
        if (spent >= budgetFen) {
            return Boolean.TRUE.equals(row.getStopEnabled()) ? BudgetStatusEnum.STOP : BudgetStatusEnum.WARN;
        }
        if (spent >= warnFen) {
            return BudgetStatusEnum.WARN;
        }
        return BudgetStatusEnum.OK;
    }

    @Override
    public boolean shouldStop(String tenantCode, String month) {
        return evaluate(tenantCode, month) == BudgetStatusEnum.STOP;
    }

    @Override
    public BillingBudgetVO overview(String tenantCode, String month) {
        BillingBudgetVO vo = new BillingBudgetVO();
        vo.setMonth(month);
        long spent = spentAmountFen(tenantCode, month);
        vo.setSpentFen(spent);

        Optional<CallBudgetDO> budget = find(tenantCode, month);
        if (budget.isEmpty()) {
            vo.setBudgetFen(0L);
            vo.setWarnPercent(80);
            vo.setStopEnabled(Boolean.TRUE);
            vo.setUsedPercent(0);
            vo.setStatus(BudgetStatusEnum.OK.getCode());
            return vo;
        }
        CallBudgetDO row = budget.get();
        long budgetFen = row.getBudgetFen() == null ? 0L : row.getBudgetFen();
        int warnPercent = row.getWarnPercent() == null || row.getWarnPercent() <= 0 ? 80 : row.getWarnPercent();
        vo.setBudgetFen(budgetFen);
        vo.setWarnPercent(warnPercent);
        vo.setStopEnabled(Boolean.TRUE.equals(row.getStopEnabled()));
        vo.setUsedPercent(budgetFen > 0 && spent > 0 ? (int) Math.min(999L, spent * 100L / budgetFen) : 0);
        vo.setStatus(evaluate(tenantCode, month).getCode());
        return vo;
    }

    @Override
    public boolean save(CallBudgetDO budget) {
        CallcenterAssert.notNull(budget, CallcenterError.Business, "预算配置不能为空");
        CallcenterAssert.isTrue(isMonth(budget.getMonth()), CallcenterError.Business, "预算月份格式应为 yyyy-MM");
        CallcenterAssert.isTrue(budget.getBudgetFen() == null || budget.getBudgetFen() >= 0L,
                CallcenterError.Business, "预算金额不能为负");
        CallcenterAssert.isTrue(budget.getWarnPercent() == null
                        || (budget.getWarnPercent() > 0 && budget.getWarnPercent() < 100),
                CallcenterError.Business, "预警阈值需在 1~99 之间");
        if (Fc.isNull(budget.getStopEnabled())) {
            budget.setStopEnabled(Boolean.TRUE);
        }
        String tenant = Fc.toStr(TenantContextHolder.getTenantCode(), TenantConstant.DEFAULT_TENANT_CODE);
        budget.setTenantCode(tenant);
        // 显式带租户查已有行（noneAs 下 SQL 不再自动注入租户）
        Optional<CallBudgetDO> existing = TenantBroker.noneAs(() -> Optional.ofNullable(
                callBudgetDao.getOne(Wrappers.getQueryWrapper()
                        .eq(CallBudgetDO::getTenantCode, tenant)
                        .eq(CallBudgetDO::getMonth, budget.getMonth()))));
        if (existing.isPresent()) {
            budget.setId(existing.get().getId());
            return callBudgetDao.updateById(budget);
        }
        return callBudgetDao.save(budget);
    }

    @Override
    public boolean changeStopEnabled(String month, Boolean stopEnabled) {
        CallcenterAssert.isTrue(isMonth(month), CallcenterError.Business, "预算月份格式应为 yyyy-MM");
        CallcenterAssert.notNull(stopEnabled, CallcenterError.Business, "停呼开关不能为空");
        String tenant = Fc.toStr(TenantContextHolder.getTenantCode(), TenantConstant.DEFAULT_TENANT_CODE);
        return TenantBroker.noneAs(() -> {
            CallBudgetDO row = callBudgetDao.getOne(Wrappers.getQueryWrapper()
                    .eq(CallBudgetDO::getTenantCode, tenant)
                    .eq(CallBudgetDO::getMonth, month));
            if (row == null) {
                row = new CallBudgetDO();
                row.setTenantCode(tenant);
                row.setMonth(month);
                row.setBudgetFen(0L);
                row.setWarnPercent(80);
                row.setStopEnabled(stopEnabled);
                return callBudgetDao.save(row);
            }
            row.setStopEnabled(stopEnabled);
            return callBudgetDao.updateById(row);
        });
    }

    private boolean isMonth(String month) {
        if (Fc.isBlank(month)) {
            return false;
        }
        try {
            YearMonth.parse(month);
            return true;
        } catch (DateTimeParseException e) {
            return false;
        }
    }
}
