package com.itxinfei.callcenter.aster.service.billing;

import com.itxinfei.callcenter.aster.dbs.dao.billing.CallLineRateDao;
import com.itxinfei.callcenter.aster.dbs.entity.billing.CallLineRateDO;
import com.itxinfei.callcenter.aster.service.billing.impl.LineRateServiceImpl;
import com.mybatisflex.core.query.QueryWrapper;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 费率读取：命中返回、未命中空、缺参不查库（避免拿 null targetId 扫全表）。
 *
 * @author itxinfei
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
}
