package com.itxinfei.callcenter.aster.service.billing;

import com.itxinfei.callcenter.aster.dbs.dao.billing.CallLineRateDao;
import com.itxinfei.callcenter.aster.dbs.entity.billing.CallLineRateDO;
import com.itxinfei.callcenter.aster.service.billing.impl.LineRateServiceImpl;
import com.itxinfei.callcenter.aster.service.support.BillingDurationCalculator;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import com.mybatisflex.core.query.QueryWrapper;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 费率读取：命中返回、未命中空、缺参不查库（避免拿 null targetId 扫全表）。
 *
 * @author itxinfei（心飞为你飞）
 */
class LineRateServiceImplTest {

    private final CallLineRateDao dao = mock(CallLineRateDao.class);
    private final ILineRateService service = new LineRateServiceImpl(dao);

    @Test
    void returnsEnabledRate() {
        CallLineRateDO rate = new CallLineRateDO();
        rate.setDimension("TRUNK");
        rate.setTargetId(5L);
        rate.setConnectFeeFen(10L);
        when(dao.getOne(any(QueryWrapper.class))).thenReturn(rate);

        Optional<CallLineRateDO> result = service.findEnabled("TRUNK", 5L);

        assertThat(result).isPresent();
        assertThat(result.get().getConnectFeeFen()).isEqualTo(10L);
    }

    @Test
    void missingRateIsEmpty() {
        when(dao.getOne(any(QueryWrapper.class))).thenReturn(null);

        assertThat(service.findEnabled("TRUNK", 99L)).isEmpty();
    }

    @Test
    void blankParamsSkipQuery() {
        assertThat(service.findEnabled(" ", 5L)).isEmpty();
        assertThat(service.findEnabled("TRUNK", null)).isEmpty();
        verify(dao, never()).getOne(any(QueryWrapper.class));
    }

    @Test
    void explicitTenantVariantQueriesWithTenant() {
        when(dao.getOne(any(QueryWrapper.class))).thenReturn(null);

        assertThat(service.findEnabled("000001", "TRUNK", 5L)).isEmpty();
        verify(dao).getOne(any(QueryWrapper.class));
    }

    private CallLineRateDO newRate() {
        CallLineRateDO rate = new CallLineRateDO();
        rate.setDimension("TRUNK");
        rate.setTargetId(5L);
        rate.setConnectFeeFen(10L);
        rate.setPerMinuteFeeFen(20L);
        return rate;
    }

    @Test
    void createFillsDefaultsAndSaves() {
        when(dao.getOne(any(QueryWrapper.class))).thenReturn(null);
        when(dao.save(any(CallLineRateDO.class))).thenReturn(true);

        CallLineRateDO rate = newRate();
        assertThat(service.create(rate)).isTrue();

        assertThat(rate.getMinSeconds()).isEqualTo(BillingDurationCalculator.DEFAULT_MIN_SECONDS);
        assertThat(rate.getRoundSeconds()).isEqualTo(BillingDurationCalculator.DEFAULT_ROUND_SECONDS);
        assertThat(rate.getEnabled()).isTrue();
        verify(dao).save(rate);
    }

    @Test
    void createRejectsNegativeFee() {
        CallLineRateDO rate = newRate();
        rate.setPerMinuteFeeFen(-1L);

        assertThatThrownBy(() -> service.create(rate))
                .isInstanceOf(CallcenterException.class)
                .hasMessageContaining("不能为负");
        verify(dao, never()).save(any(CallLineRateDO.class));
    }

    @Test
    void createRejectsDuplicateTarget() {
        when(dao.getOne(any(QueryWrapper.class))).thenReturn(newRate());

        assertThatThrownBy(() -> service.create(newRate()))
                .isInstanceOf(CallcenterException.class)
                .hasMessageContaining("已有费率配置");
        verify(dao, never()).save(any(CallLineRateDO.class));
    }

    @Test
    void updateRejectsMissingRow() {
        when(dao.getById(7L)).thenReturn(null);

        CallLineRateDO rate = newRate();
        rate.setId(7L);
        assertThatThrownBy(() -> service.update(rate))
                .isInstanceOf(CallcenterException.class)
                .hasMessageContaining("不存在");
        verify(dao, never()).updateById(any(CallLineRateDO.class));
    }

    @Test
    void deleteRejectsMissingRow() {
        when(dao.getById(8L)).thenReturn(null);

        assertThatThrownBy(() -> service.delete(8L))
                .isInstanceOf(CallcenterException.class)
                .hasMessageContaining("不存在");
        verify(dao, never()).removeById(any());
    }

    @Test
    void changeEnabledUpdatesExistingRow() {
        CallLineRateDO existing = newRate();
        existing.setId(9L);
        existing.setEnabled(Boolean.TRUE);
        when(dao.getById(9L)).thenReturn(existing);
        when(dao.updateById(any(CallLineRateDO.class))).thenReturn(true);

        assertThat(service.changeEnabled(9L, Boolean.FALSE)).isTrue();

        assertThat(existing.getEnabled()).isFalse();
        verify(dao).updateById(existing);
    }
}
