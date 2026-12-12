package com.itxinfei.callcenter.aster.service.support;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.row.Row;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.mapper.CallInfoMapper;
import com.itxinfei.callcenter.aster.dbs.dao.customer.CallCustomerDao;
import com.itxinfei.callcenter.aster.dbs.dao.customer.mapper.CallCustomerMapper;
import com.itxinfei.callcenter.aster.dbs.entity.customer.CallCustomerDO;
import com.itxinfei.callcenter.aster.pojo.vo.customer.CustomerVO;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.rsp.Pg;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 档案列表通话统计 + 接通自动建档。
 *
 * <p>统计口径必须和弹屏一致（都出自 {@code call_info}），且一次 {@code group by} 查完整页，
 * 不允许退化成逐条 count 把列表接口拖成 N+1。</p>
 */
@ExtendWith(MockitoExtension.class)
class CallCustomerServiceStatsTest {

    @Mock
    private CallCustomerDao customerDao;

    @Mock
    private CallInfoDao callInfoDao;

    private CallCustomerService service;

    @BeforeEach
    void setUp() {
        service = new CallCustomerService(customerDao, callInfoDao);
    }

    @Test
    void pageFillsCallStatsInOneAggregateQuery() {
        CallCustomerMapper customerMapper = mock(CallCustomerMapper.class);
        CallInfoMapper infoMapper = mock(CallInfoMapper.class);
        CallCustomerDO first = new CallCustomerDO().setId(1L).setPhone("13800138000");
        CallCustomerDO second = new CallCustomerDO().setId(2L).setPhone("13900139000");
        when(customerDao.getMapper()).thenReturn(customerMapper);
        when(customerMapper.pageAs(any(Page.class), any(), eq(CallCustomerDO.class)))
                .thenReturn(Pg.of(2L, List.of(first, second)));
        when(callInfoDao.getMapper()).thenReturn(infoMapper);
        when(infoMapper.selectRowsByQuery(any(QueryWrapper.class))).thenReturn(List.of(
                row("13800138000", 5L, 3L, new Date(1767225600000L))));

        PaginationContext.setPageNum(1);
        PaginationContext.setPageSize(20);
        try {
            Pg<CustomerVO> pg = service.page(null, null);

            assertEquals(2L, pg.getTotal());
            CustomerVO vo = pg.getList().get(0);
            assertEquals(5, vo.getTotalCalls());
            assertEquals(3, vo.getConnectedCalls());
            assertEquals(LocalDateTime.ofInstant(new Date(1767225600000L).toInstant(), ZoneId.systemDefault()),
                    vo.getLastCallTime());
            // 没有通话记录的号码不填，保持 null，前端按 0 次展示
            assertNull(pg.getList().get(1).getTotalCalls());
        } finally {
            PaginationContext.removePageNum();
            PaginationContext.removePageSize();
        }
        // 整页只查一次聚合，不逐条 count
        verify(infoMapper).selectRowsByQuery(any(QueryWrapper.class));
    }

    @Test
    void pageWithoutCustomersSkipsAggregate() {
        CallCustomerMapper customerMapper = mock(CallCustomerMapper.class);
        CallInfoMapper infoMapper = mock(CallInfoMapper.class);
        when(customerDao.getMapper()).thenReturn(customerMapper);
        when(customerMapper.pageAs(any(Page.class), any(), eq(CallCustomerDO.class)))
                .thenReturn(Pg.of(0L, List.of()));

        PaginationContext.setPageNum(1);
        PaginationContext.setPageSize(20);
        Pg<CustomerVO> pg;
        try {
            pg = service.page(null, null);
        } finally {
            PaginationContext.removePageNum();
            PaginationContext.removePageSize();
        }

        assertTrue(pg.getList().isEmpty());
        verifyNoInteractions(infoMapper);
    }

    @Test
    void autoCreateSavesPlaceholderOnlyWhenAbsent() {
        when(customerDao.list(any(QueryWrapper.class))).thenReturn(List.of());

        service.autoCreateIfAbsent("13800138000");

        ArgumentCaptor<CallCustomerDO> captor = ArgumentCaptor.forClass(CallCustomerDO.class);
        verify(customerDao).save(captor.capture());
        assertEquals(Integer.valueOf(CallCustomerService.SOURCE_AUTO), captor.getValue().getSource());
        assertEquals("13800138000", captor.getValue().getPhone());
        // 占位档案只有号码，姓名等字段留给坐席后面补
        assertNull(captor.getValue().getName());
    }

    @Test
    void autoCreateSkipsWhenArchiveExists() {
        when(customerDao.list(any(QueryWrapper.class)))
                .thenReturn(List.of(new CallCustomerDO().setId(9L).setPhone("13800138000")));

        service.autoCreateIfAbsent("13800138000");

        verify(customerDao, never()).save(any());
    }

    /** 并发下两条线程同时建同号档案，唯一键冲突属正常竞态，吞掉即可 */
    @Test
    void autoCreateSwallowsDuplicateKey() {
        when(customerDao.list(any(QueryWrapper.class))).thenReturn(List.of());
        doThrow(new DuplicateKeyException("uk_itxinfei-callcenter_customer_phone")).when(customerDao).save(any());

        assertDoesNotThrow(() -> service.autoCreateIfAbsent("13800138000"));
    }

    /** 分机号这类短号不是客户号码，挡在门外，连查都不查 */
    @Test
    void autoCreateRejectsShortOrBlankPhone() {
        service.autoCreateIfAbsent("3002");
        service.autoCreateIfAbsent("   ");

        verifyNoInteractions(customerDao);
    }

    private static Row row(String phone, long total, long connected, Date lastCallTime) {
        Row row = new Row();
        row.put("phone", phone);
        row.put("total_calls", total);
        row.put("connected_calls", connected);
        row.put("last_call_time", lastCallTime);
        return row;
    }
}
