package com.itxinfei.callcenter.aster.listener;

import com.itxinfei.callcenter.aster.dbs.dao.asterisk.QueueMembersDao;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.pojo.vo.attend.GroupAttendStatusVO;
import com.itxinfei.callcenter.aster.service.support.MobileLegRegistry;
import com.itxinfei.callcenter.aster.utils.PhoneMasker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.asteriskjava.manager.event.AgentCalledEvent;
import org.asteriskjava.manager.event.AgentConnectEvent;
import org.asteriskjava.manager.event.HangupEvent;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.aster.internal.ami.annotation.AmiEvent;
import com.itxinfei.callcenter.aster.internal.ami.annotation.AmiListener;
import com.itxinfei.callcenter.platform.util.Fc;

/**
 * 手机坐席状态事件监听器。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Order(30)
@Component
@AmiListener({AgentCalledEvent.class, AgentConnectEvent.class, HangupEvent.class})
@RequiredArgsConstructor
public class MobileAgentStatusListener extends CallListener {

    private final CallInfoDao callInfoDao;
    private final MobileLegRegistry mobileLegRegistry;
    private final QueueMembersDao queueMembersDao;

    /**
     * 队列呼叫手机成员（AgentCalled）：建立成员腿关联（uniqueid -> agentId|callInfoId）。
     * <p>手机成员判定：{@code interface} 含 {@code @}（中继串）。关联建立后，成员腿的后续通道事件
     * （NewState/HangupRequest/Hangup）才能被通话记录/通知监听器正确归因到坐席。
     */
    @AmiEvent(AgentCalledEvent.class)
    public void agentCalledEvent(AgentCalledEvent event) {
        boolean mobile = mobileLegRegistry.isMobileMember(event.getInterface());
        // 中继串 interface=PJSIP/{号码}@{线路ID} 内含完整手机号，必须脱敏
        log.info("[MobileAgent][Status] AgentCalled, interface={}, isMobile={}, memberName={}, destUniqueId={}, linkedId={}",
                PhoneMasker.mask(event.getInterface()), mobile, event.getMemberName(), event.getDestUniqueId(), event.getLinkedId());
        if (!mobile) {
            return;
        }
        CallInfoDO callInfoDo = callInfoDao.getOneByField(CallInfoDO::getLinkedId, event.getLinkedId());
        if (Fc.isNull(callInfoDo)) {
            return;
        }
        mobileLegRegistry.bind(event.getDestUniqueId(), event.getMemberName(), callInfoDo.getId());
    }

    /**
     * 手机成员接通（AgentConnect）：置忙闲锁 + paused，防并发二次路由；并兜底建关联（AgentCalled 缺失时）。
     * <p>手机成员无 SIP 设备态，队列无法据设备忙闲拦截二次路由，故接通即置忙。
     */
    @AmiEvent(AgentConnectEvent.class)
    public void agentConnectEvent(AgentConnectEvent event) {
        boolean mobile = mobileLegRegistry.isMobileMember(event.getInterface());
        // 中继串 interface=PJSIP/{号码}@{线路ID} 内含完整手机号，必须脱敏
        log.info("[MobileAgent][Status] AgentConnect, interface={}, isMobile={}, memberName={}, destUniqueId={}, linkedId={}",
                PhoneMasker.mask(event.getInterface()), mobile, event.getMemberName(), event.getDestUniqueId(), event.getLinkedId());
        if (!mobile) {
            return;
        }
        String agentId = event.getMemberName();
        // 忙闲锁 + paused：接通即置忙
        mobileLegRegistry.markBusy(agentId);
        queueMembersDao.updatePaused(new GroupAttendStatusVO().setPaused(Boolean.TRUE).setMembername(agentId));
        // 兜底建关联（AgentCalled 缺失时）
        String agentLegUniqueId = event.getDestUniqueId();
        CallInfoDO callInfoDo = callInfoDao.getOneByField(CallInfoDO::getLinkedId, event.getLinkedId());
        if (Fc.notNull(callInfoDo) && Fc.isNotBlank(agentLegUniqueId)) {
            mobileLegRegistry.bind(agentLegUniqueId, agentId, callInfoDo.getId());
        }
    }

    /**
     * 手机坐席成员腿挂机（Hangup）：复位忙闲锁与 paused（结合上线态），并解除成员腿关联。
     * <p>结合上线态复位 paused：仅在线坐席恢复可用，避免把已下线坐席误置可用。
     */
    @AmiEvent(HangupEvent.class)
    public void hangupEvent(HangupEvent event) {
        String agentId = mobileLegRegistry.agentId(event.getUniqueId());
        if (Fc.isBlank(agentId)) {
            // 非手机成员腿（或未建关联），与本类无关
            return;
        }
        // 复位忙闲锁
        mobileLegRegistry.clearBusy(agentId);
        queueMembersDao.updatePaused(new GroupAttendStatusVO().setPaused(Boolean.FALSE).setMembername(agentId));
        // 解除成员腿关联
        mobileLegRegistry.unbind(event.getUniqueId());
    }

}
