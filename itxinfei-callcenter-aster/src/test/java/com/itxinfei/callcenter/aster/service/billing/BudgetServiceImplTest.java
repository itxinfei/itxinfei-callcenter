package com.itxinfei.callcenter.aster.service.billing;

import com.itxinfei.callcenter.aster.constants.BudgetStatusEnum;
import com.itxinfei.callcenter.aster.dbs.dao.billing.CallBillDailyDao;
import com.itxinfei.callcenter.aster.dbs.dao.billing.CallBudgetDao;
import com.itxinfei.callcenter.aster.dbs.entity.billing.CallBillDailyDO;
import com.itxinfei.callcenter.aster.dbs.entity.billing.CallBudgetDO;
import com.itxinfei.callcenter.aster.service.billing.impl.BudgetServiceImpl;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import com.mybatisflex.core.query.QueryWrapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 预算状态：未配预算不拦、80% 预警、100% 停呼可控、账单读失败 fail-open。
 *
 * @author itxinfei（心飞为你飞）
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

    @Test
    void saveInsertsWhenMonthNotConfigured() {
        when(budgetDao.getOne(any(QueryWrapper.class))).thenReturn(null);
        when(budgetDao.save(any(CallBudgetDO.class))).thenReturn(true);

        CallBudgetDO row = new CallBudgetDO();
        row.setMonth("2027-01");
        row.setBudgetFen(50_000L);

        assertThat(service.save(row)).isTrue();

        verify(budgetDao).save(row);
        assertThat(row.getStopEnabled()).isTrue();
    }

    @Test
    void saveUpdatesExistingRowById() {
        CallBudgetDO existing = budget(30_000L, 80, true);
        existing.setId(9L);
        when(budgetDao.getOne(any(QueryWrapper.class))).thenReturn(existing);
        when(budgetDao.updateById(any(CallBudgetDO.class))).thenReturn(true);

        CallBudgetDO row = new CallBudgetDO();
        row.setMonth(MONTH);
        row.setBudgetFen(60_000L);

        assertThat(service.save(row)).isTrue();

        verify(budgetDao).updateById(row);
        assertThat(row.getId()).isEqualTo(9L);
    }

    @Test
    void saveRejectsNegativeAndBadWarnPercent() {
        CallBudgetDO negative = new CallBudgetDO();
        negative.setMonth(MONTH);
        negative.setBudgetFen(-1L);
        assertThatThrownBy(() -> service.save(negative))
                .isInstanceOf(CallcenterException.class)
                .hasMessageContaining("不能为负");

        CallBudgetDO badWarn = new CallBudgetDO();
        badWarn.setMonth(MONTH);
        badWarn.setBudgetFen(100L);
        badWarn.setWarnPercent(0);
        assertThatThrownBy(() -> service.save(badWarn))
                .isInstanceOf(CallcenterException.class)
                .hasMessageContaining("预警阈值");

        verify(budgetDao, org.mockito.Mockito.never()).save(any(CallBudgetDO.class));
    }

    @Test
    void changeStopEnabledCreatesMinimalRowWhenMissing() {
        when(budgetDao.getOne(any(QueryWrapper.class))).thenReturn(null);
        when(budgetDao.save(any(CallBudgetDO.class))).thenAnswer(invocation -> {
            CallBudgetDO saved = invocation.getArgument(0);
            assertThat(saved.getMonth()).isEqualTo(MONTH);
            assertThat(saved.getBudgetFen()).isZero();
            assertThat(saved.getWarnPercent()).isEqualTo(80);
            return true;
        });

        assertThat(service.changeStopEnabled(MONTH, Boolean.FALSE)).isTrue();

        verify(budgetDao).save(any(CallBudgetDO.class));
    }

    @Test
    void changeStopEnabledUpdatesExistingRow() {
        CallBudgetDO existing = budget(10_000L, 80, true);
        existing.setId(4L);
        when(budgetDao.getOne(any(QueryWrapper.class))).thenReturn(existing);
        when(budgetDao.updateById(any(CallBudgetDO.class))).thenReturn(true);

        assertThat(service.changeStopEnabled(MONTH, Boolean.FALSE)).isTrue();

        assertThat(existing.getStopEnabled()).isFalse();
        verify(budgetDao).updateById(existing);
    }
}
