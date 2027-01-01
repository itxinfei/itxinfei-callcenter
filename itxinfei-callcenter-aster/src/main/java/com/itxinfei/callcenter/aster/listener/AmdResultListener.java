package com.itxinfei.callcenter.aster.listener;

import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.service.impl.CallRecordRecorder;
import com.itxinfei.callcenter.aster.service.support.AmdDetector;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantBroker;
import com.itxinfei.callcenter.platform.util.Fc;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.aster.internal.ami.annotation.AmiEvent;
import com.itxinfei.callcenter.aster.internal.ami.annotation.AmiListener;
import com.itxinfei.callcenter.aster.internal.ami.listener.EventAbstractListener;

/**
 * AMD 结果回传监听。
 *
 * <p>坐席人工外呼的 Dial 是阻塞调用，AGI 里跑 AMD 时对方问候语已经放完（结果必然 NOTSURE），
 * 所以改由 dialplan 的 M() 宏在被叫接通瞬间执行 {@code AMD()}，再用 UserEvent 把
 * {@code linked_id/状态} 抛回来（D-T56-04）。这里只负责把结果落到对应的 call_info 上。</p>
 *
 * <p>{@link AmdEvent} 必须注册到 asterisk-java（{@code registerUserEventClass}）才会被实例化，
 * 否则未知用户事件只会得到一个丢光自定义头的 {@code ManagerEvent}。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Order(60)
@Component
@AmiListener({AmdEvent.class})
@RequiredArgsConstructor
public class AmdResultListener extends EventAbstractListener {

    private final CallInfoDao callInfoDao;
    private final CallRecordRecorder callRecordRecorder;

    @AmiEvent(AmdEvent.class)
    public void onAmdResult(AmdEvent event) {
        try {
            String linkedId = trimToNull(event.getLinkedId());
            String status = trimToNull(event.getStatus());
            if (Fc.isBlank(linkedId) || Fc.isBlank(status)) {
                log.warn("[AMD] 事件缺少 linkedId/status，忽略==>>channel={}", event.getChannel());
                return;
            }
            CallInfoDO call = callInfoDao.getOneByField(CallInfoDO::getLinkedId, linkedId);
            if (call == null) {
                log.warn("[AMD] 未找到通话记录==>>linkedId={}, status={}", linkedId, status);
                return;
            }
            // AMI 线程没有租户上下文，按这通电话的租户落库
            TenantBroker.runAs(call.getTenantCode(),
                    tenant -> callRecordRecorder.applyAmdResult(call, status));
        } catch (Exception exception) {
            // 事件线程不能因为单条检测异常中断
            log.warn("[AMD] 事件处理失败，不影响通话==>>error={}", exception.toString());
        }
    }

    private static String trimToNull(String value) {
        return Fc.isBlank(value) ? null : value.trim();
    }
}
