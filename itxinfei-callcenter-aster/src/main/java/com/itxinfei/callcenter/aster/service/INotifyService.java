package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.pojo.vo.ticket.NotifyQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.ticket.NotifyVO;
import com.itxinfei.callcenter.platform.rsp.Pg;

import java.util.Collection;

/**
 * 站内通知服务。
 *
 * <p>发送失败只记日志不抛异常：通知是伴随动作，不能让它把派单、关单这些主流程带崩。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
public interface INotifyService {

    /** 工单派给个人 */
    int TYPE_ASSIGN = 1;
    /** 工单挂在组里待认领 */
    int TYPE_GROUP_CLAIM = 2;
    /** 工单被组内成员认领，告知创建人 */
    int TYPE_CLAIMED = 3;
    /** 工单关闭，告知创建人 */
    int TYPE_CLOSED = 4;
    /** SLA 即将/已经超时催办 */
    int TYPE_OVERDUE = 5;

    /**
     * 给单个用户发一条通知；同一业务同一类型重复发会被幂等键挡掉。
     */
    void send(Long userId, int type, String title, String content, Long bizId);

    /**
     * 给一批用户发通知（自动去重），用于「派给组，全组都收到」。
     */
    void sendToUsers(Collection<Long> userIds, int type, String title, String content, Long bizId);

    /**
     * 未读数，给前端红点用。
     */
    long unreadCount(Long userId);

    /**
     * 我的通知分页，出参为 {@link NotifyVO}（DEC-17：不再裸返实体）。
     */
    Pg<NotifyVO> page(NotifyQueryVO query);

    /**
     * 标记一条已读，只能读自己的。
     *
     * @return 是否成功
     */
    boolean read(Long id, Long userId);

    /**
     * 全部已读。
     *
     * @return 受影响条数
     */
    int readAll(Long userId);
}
