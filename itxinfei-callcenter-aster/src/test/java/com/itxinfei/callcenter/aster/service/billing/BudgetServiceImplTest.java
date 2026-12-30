package com.itxinfei.callcenter.aster.service.billing;

import com.itxinfei.callcenter.aster.constants.BudgetStatusEnum;
import com.itxinfei.callcenter.aster.dbs.dao.billing.CallBillDailyDao;
import com.itxinfei.callcenter.aster.dbs.dao.billing.CallBudgetDao;
import com.itxinfei.callcenter.aster.dbs.entity.billing.CallBillDailyDO;
import com.itxinfei.callcenter.aster.dbs.entity.billing.CallBudgetDO;
import com.itxinfei.callcenter.aster.service.billing.impl.BudgetServiceImpl;
import com.mybatisflex.core.query.QueryWrapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 预算状态：未配预算不拦、80% 预警、100% 停呼可控、账单读失败 fail-open。
 *
 * @author itxinfei
 */
class BudgetServiceImplTest {

    private final CallBudgetDao budgetDao = mock(CallBudgetDao.class);
    private final CallBillDailyDao billDailyDao = mock(CallBillDailyDao.class);
    private final IBudgetService service = new BudgetServiceImpl(budgetDao, billDailyDao);

    private static final String TENANT = "000001";
    private static final String MONTH = "2026-12";

    private CallBudgetDO budget(long budgetFen, int warnPercent, boolean stopEnabled) {
        CallBudgetDO row = new CallBudgetDO();
        row.setTenantCode(TENANT);
        row.setMonth(MONTH);
        row.setBudgetFen(budgetFen);
        row.setWarnPercent(warnPercent);
        row.setStopEnabled(stopEnabled);
        return row;
    }

    private void givenSpent(long fen) {
        CallBillDailyDO row = new CallBillDailyDO();
        row.setAmountFen(fen);
        when(billDailyDao.list(any(QueryWrapper.class))).thenReturn(List.of(row));
    }

    @Test
    void noBudgetMeansNoControl() {
        when(budgetDao.getOne(any(QueryWrapper.class))).thenReturn(null);

        assertThat(service.evaluate(TENANT, MONTH)).isEqualTo(BudgetStatusEnum.OK);
        assertThat(service.shouldStop(TENANT, MONTH)).isFalse();
    }

    @Test
    void belowWarnThresholdIsOk() {
        when(budgetDao.getOne(any(QueryWrapper.class))).thenReturn(budget(10_000L, 80, true));
        givenSpent(7_999L);

        assertThat(service.evaluate(TENANT, MONTH)).isEqualTo(BudgetStatusEnum.OK);
    }

    @Test
    void reachWarnThresholdOnlyWarns() {
        when(budgetDao.getOne(any(QueryWrapper.class))).thenReturn(budget(10_000L, 80, true));
        givenSpent(8_000L);

        assertThat(service.evaluate(TENANT, MONTH)).isEqualTo(BudgetStatusEnum.WARN);
        assertThat(service.shouldStop(TENANT, MONTH)).isFalse();
    }

    @Test
    void reachBudgetStopsWhenAllowed() {
        when(budgetDao.getOne(any(QueryWrapper.class))).thenReturn(budget(10_000L, 80, true));
        givenSpent(10_000L);

        assertThat(service.evaluate(TENANT, MONTH)).isEqualTo(BudgetStatusEnum.STOP);
        assertThat(service.shouldStop(TENANT, MONTH)).isTrue();
    }

    @Test
    void reachBudgetOnlyWarnsWhenStopDisabled() {
        when(budgetDao.getOne(any(QueryWrapper.class))).thenReturn(budget(10_000L, 80, false));
        givenSpent(12_000L);

        assertThat(service.evaluate(TENANT, MONTH)).isEqualTo(BudgetStatusEnum.WARN);
        assertThat(service.shouldStop(TENANT, MONTH)).isFalse();
    }

    @Test
    void billReadFailureFailsOpen() {
        when(budgetDao.getOne(any(QueryWrapper.class))).thenReturn(budget(10_000L, 80, true));
        when(billDailyDao.list(any(QueryWrapper.class))).thenThrow(new IllegalStateException("db down"));

        assertThat(service.spentAmountFen(TENANT, MONTH)).isEqualTo(-1L);
        assertThat(service.evaluate(TENANT, MONTH)).isEqualTo(BudgetStatusEnum.OK);
        assertThat(service.shouldStop(TENANT, MONTH)).isFalse();
    }

    @Test
    void invalidMonthDoesNotQuery() {
        assertThat(service.find(TENANT, "2026/12")).isEmpty();
        assertThat(service.spentAmountFen(TENANT, "abc")).isEqualTo(-1L);
    }

    @Test
    void overviewWithoutBudgetShowsZeroAndOk() {
        when(budgetDao.getOne(any(QueryWrapper.class))).thenReturn(null);
        givenSpent(500L);

        var vo = service.overview(TENANT, MONTH);

        assertThat(vo.getBudgetFen()).isZero();
        assertThat(vo.getSpentFen()).isEqualTo(500L);
        assertThat(vo.getUsedPercent()).isZero();
        assertThat(vo.getStatus()).isEqualTo(BudgetStatusEnum.OK.getCode());
    }

    @Test
    void overviewComputesPercentAndStopStatus() {
        when(budgetDao.getOne(any(QueryWrapper.class))).thenReturn(budget(10_000L, 80, true));
        givenSpent(10_000L);

        var vo = service.overview(TENANT, MONTH);

        assertThat(vo.getBudgetFen()).isEqualTo(10_000L);
        assertThat(vo.getUsedPercent()).isEqualTo(100);
        assertThat(vo.getStatus()).isEqualTo(BudgetStatusEnum.STOP.getCode());
        assertThat(vo.getStopEnabled()).isTrue();
    }
}
