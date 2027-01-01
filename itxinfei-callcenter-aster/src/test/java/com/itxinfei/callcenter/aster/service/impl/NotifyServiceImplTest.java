package com.itxinfei.callcenter.aster.service.impl;

import com.mybatisflex.core.paginate.Page;
import com.itxinfei.callcenter.aster.dbs.dao.ticket.CallNotifyDao;
import com.itxinfei.callcenter.aster.dbs.dao.ticket.mapper.CallNotifyMapper;
import com.itxinfei.callcenter.aster.dbs.entity.ticket.CallNotifyDO;
import com.itxinfei.callcenter.aster.pojo.vo.ticket.NotifyQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.ticket.NotifyVO;
import com.itxinfei.callcenter.aster.service.INotifyService;
import com.itxinfei.callcenter.platform.rsp.Pg;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 站内通知服务单测：幂等、红点、已读。
 *
 * @author itxinfei（心飞为你飞）
 */
@ExtendWith(MockitoExtension.class)
class NotifyServiceImplTest {

    @Mock
    private CallNotifyDao notifyDao;
    @Mock
    private CallNotifyMapper notifyMapper;
    @InjectMocks
    private NotifyServiceImpl service;

    @Test
    void sendIgnoresBlankUser() {
        service.send(null, INotifyService.TYPE_ASSIGN, "t", "c", 1L);
        service.send(0L, INotifyService.TYPE_ASSIGN, "t", "c", 1L);
        verifyNoInteractions(notifyDao);
    }

    @Test
    void sendDedupesSameBizAndType() {
        when(notifyDao.getOne(any(com.mybatisflex.core.query.QueryWrapper.class))).thenReturn(new CallNotifyDO());
        service.send(4L, INotifyService.TYPE_ASSIGN, "t", "c", 7L);
        verify(notifyDao, never()).save(any());
    }

    @Test
    void sendPersistsOnce() {
        when(notifyDao.getOne(any(com.mybatisflex.core.query.QueryWrapper.class))).thenReturn(null);
        service.send(4L, INotifyService.TYPE_ASSIGN, "工单派给你", "内容", 7L);
        ArgumentCaptor<CallNotifyDO> captor = ArgumentCaptor.forClass(CallNotifyDO.class);
        verify(notifyDao).save(captor.capture());
        CallNotifyDO row = captor.getValue();
        assertEquals(4L, row.getUserId());
        assertEquals(INotifyService.TYPE_ASSIGN, row.getType());
        assertEquals("ticket", row.getBizType());
        assertEquals(7L, row.getBizId());
        assertEquals(0, row.getReadStatus());
        assertEquals("工单派给你", row.getTitle());
    }

    @Test
    void sendToUsersDedupes() {
        when(notifyDao.getOne(any(com.mybatisflex.core.query.QueryWrapper.class))).thenReturn(null);
        service.sendToUsers(List.of(2L, 2L, 3L), INotifyService.TYPE_GROUP_CLAIM, "t", "c", 1L);
        verify(notifyDao, times(2)).save(any());
    }

    @Test
    void unreadCountDelegatesToMapper() {
        when(notifyDao.getMapper()).thenReturn(notifyMapper);
        when(notifyMapper.selectCountByQuery(any())).thenReturn(5L);
        assertEquals(5L, service.unreadCount(4L));
        assertEquals(0L, service.unreadCount(null));
    }

    @Test
    void pageWithoutUserIsEmpty() {
        Pg<NotifyVO> pg = service.page(new NotifyQueryVO());
        assertEquals(0L, pg.getTotal());
        assertTrue(pg.getList().isEmpty());
    }

    @Test
    void pageDelegatesToPageAs() {
        when(notifyDao.getMapper()).thenReturn(notifyMapper);
        when(notifyMapper.pageAs(any(Page.class), any(), eq(CallNotifyDO.class)))
                .thenReturn(Pg.of(3, List.of(new CallNotifyDO())));
        NotifyQueryVO query = new NotifyQueryVO();
        query.setUserId(4L);
        query.setReadStatus(0);
        // 测试线程没有请求上下文，手动塞分页参数，结束再清掉
        com.itxinfei.callcenter.platform.dbs.page.PaginationContext.setPageNum(1);
        com.itxinfei.callcenter.platform.dbs.page.PaginationContext.setPageSize(10);
        try {
            assertEquals(3L, service.page(query).getTotal());
        } finally {
            com.itxinfei.callcenter.platform.dbs.page.PaginationContext.removePageNum();
            com.itxinfei.callcenter.platform.dbs.page.PaginationContext.removePageSize();
        }
    }

    @Test
    void readRejectsForeignUser() {
        when(notifyDao.getById(1L)).thenReturn(new CallNotifyDO().setId(1L).setUserId(9L));
        assertTrue(!service.read(1L, 4L));
        verify(notifyDao, never()).updateById(any());
    }

    @Test
    void readMarksOwnUnread() {
        when(notifyDao.getById(1L)).thenReturn(
                new CallNotifyDO().setId(1L).setUserId(4L).setReadStatus(0));
        assertTrue(service.read(1L, 4L));
        ArgumentCaptor<CallNotifyDO> captor = ArgumentCaptor.forClass(CallNotifyDO.class);
        verify(notifyDao).updateById(captor.capture());
        assertEquals(1, captor.getValue().getReadStatus());
        assertNotNull(captor.getValue().getReadTime());
    }

    @Test
    void readOwnAlreadyReadDoesNotUpdate() {
        when(notifyDao.getById(1L)).thenReturn(
                new CallNotifyDO().setId(1L).setUserId(4L).setReadStatus(1));
        assertTrue(service.read(1L, 4L));
        verify(notifyDao, never()).updateById(any());
    }

    @Test
    void readAllDelegates() {
        when(notifyDao.markAllRead(4L)).thenReturn(3);
        assertEquals(3, service.readAll(4L));
        assertEquals(0, service.readAll(0L));
    }
}
