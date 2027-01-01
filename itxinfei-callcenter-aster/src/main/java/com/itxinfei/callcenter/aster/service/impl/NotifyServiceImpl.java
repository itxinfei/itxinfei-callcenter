package com.itxinfei.callcenter.aster.service.impl;

import cn.hutool.core.util.StrUtil;
import com.itxinfei.callcenter.aster.dbs.dao.ticket.CallNotifyDao;
import com.itxinfei.callcenter.aster.dbs.entity.ticket.CallNotifyDO;
import com.itxinfei.callcenter.aster.pojo.vo.ticket.NotifyQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.ticket.NotifyVO;
import com.itxinfei.callcenter.aster.service.INotifyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.rsp.Pg;

import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * 站内通知实现。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotifyServiceImpl implements INotifyService {

    private static final String BIZ_TYPE_TICKET = "ticket";

    private final CallNotifyDao notifyDao;

    @Override
    public void send(Long userId, int type, String title, String content, Long bizId) {
        if (userId == null || userId <= 0) {
            return;
        }
        try {
            boolean exists = notifyDao.getOne(Wrappers.getQueryWrapper()
                    .eq(CallNotifyDO::getBizType, BIZ_TYPE_TICKET)
                    .eq(CallNotifyDO::getBizId, bizId)
                    .eq(CallNotifyDO::getUserId, userId)
                    .eq(CallNotifyDO::getType, type)) != null;
            if (exists) {
                return;
            }
            notifyDao.save(new CallNotifyDO()
                    .setUserId(userId)
                    .setType(type)
                    .setTitle(StrUtil.maxLength(StrUtil.nullToEmpty(title), 128))
                    .setContent(StrUtil.maxLength(StrUtil.nullToEmpty(content), 500))
                    .setBizType(BIZ_TYPE_TICKET)
                    .setBizId(bizId)
                    .setReadStatus(0));
        } catch (Exception exception) {
            log.warn("[Notify] 发送失败 user={} type={} biz={}: {}", userId, type, bizId, exception.getMessage());
        }
    }

    @Override
    public void sendToUsers(Collection<Long> userIds, int type, String title, String content, Long bizId) {
        if (userIds == null || userIds.isEmpty()) {
            return;
        }
        // 同一个人可能在多个坐席身份里出现，去重后再发
        for (Long userId : new LinkedHashSet<>(userIds)) {
            send(userId, type, title, content, bizId);
        }
    }

    @Override
    public long unreadCount(Long userId) {
        if (userId == null || userId <= 0) {
            return 0;
        }
        return notifyDao.getMapper().selectCountByQuery(Wrappers.getQueryWrapper()
                .eq(CallNotifyDO::getUserId, userId)
                .eq(CallNotifyDO::getReadStatus, 0));
    }

    @Override
    public Pg<NotifyVO> page(NotifyQueryVO query) {
        if (query == null || query.getUserId() == null || query.getUserId() <= 0) {
            return Pg.of(0, List.of());
        }
        var wrapper = Wrappers.getQueryWrapper()
                .eq(CallNotifyDO::getUserId, query.getUserId())
                .eq(CallNotifyDO::getReadStatus, query.getReadStatus(),
                        query.getReadStatus() != null)
                .orderBy(CallNotifyDO::getCreateTime, false);
        Pg<CallNotifyDO> source = notifyDao.getMapper().pageAs(PaginationContext.page(), wrapper, CallNotifyDO.class);
        return Pg.of(source.getTotal(), source.getList().stream().map(this::toVO).toList());
    }

    @Override
    public boolean read(Long id, Long userId) {
        if (id == null || userId == null || userId <= 0) {
            return false;
        }
        CallNotifyDO item = notifyDao.getById(id);
        if (item == null || !userId.equals(item.getUserId())) {
            return false;
        }
        if (Integer.valueOf(1).equals(item.getReadStatus())) {
            return true;
        }
        item.setReadStatus(1).setReadTime(new Date());
        notifyDao.updateById(item);
        return true;
    }

    @Override
    public int readAll(Long userId) {
        try {
            return notifyDao.markAllRead(userId);
        } catch (Exception exception) {
            log.warn("[Notify] 全部已读失败 user={}: {}", userId, exception.getMessage());
            return 0;
        }
    }

    /**
     * DEC-17：对外只给 VO，基类内部字段不再出现在响应里。
     */
    private NotifyVO toVO(CallNotifyDO notify) {
        NotifyVO vo = new NotifyVO();
        BeanUtils.copyProperties(notify, vo);
        return vo;
    }
}
