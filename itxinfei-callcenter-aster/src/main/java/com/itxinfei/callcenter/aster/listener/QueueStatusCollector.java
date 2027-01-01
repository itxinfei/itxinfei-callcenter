package com.itxinfei.callcenter.aster.listener;

import com.itxinfei.callcenter.aster.internal.ami.annotation.AmiEvent;
import com.itxinfei.callcenter.aster.internal.ami.annotation.AmiListener;
import com.itxinfei.callcenter.aster.internal.ami.listener.EventAbstractListener;
import com.itxinfei.callcenter.aster.realtime.QueueStatusRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.asteriskjava.manager.event.QueueParamsEvent;
import org.asteriskjava.manager.event.QueueStatusCompleteEvent;
import org.springframework.stereotype.Component;

/**
 * 采集 AMI {@code QueueStatus} 推送的队列实时参数，写入 {@link QueueStatusRegistry}。
 *
 * <p>Asterisk 在收到 {@code QueueStatusAction} 后会先推每个队列的 {@link QueueParamsEvent}
 * （calls=当前排队数、holdTime=最长等待），最后推 {@link QueueStatusCompleteEvent} 收尾；
 * 采集器只登记数据，轮询发起点在 {@code QueueStatusPoller}。</p>
 *
 * <p>异常一律吞掉：监听器跑在 AMI 线程上，抛异常会连累同一连接的其他事件。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@AmiListener({QueueParamsEvent.class, QueueStatusCompleteEvent.class})
@RequiredArgsConstructor
public class QueueStatusCollector extends EventAbstractListener {

    private final QueueStatusRegistry queueStatusRegistry;

    @AmiEvent(QueueParamsEvent.class)
    public void onParams(QueueParamsEvent event) {
        try {
            queueStatusRegistry.update(event.getQueue(), event.getCalls(), event.getHoldTime());
        } catch (Exception e) {
            log.warn("[QueueStatus] 队列参数登记失败==>>queue={}, err={}", event.getQueue(), e.getMessage());
        }
    }

    @AmiEvent(QueueStatusCompleteEvent.class)
    public void onComplete(QueueStatusCompleteEvent event) {
        queueStatusRegistry.complete();
        log.debug("[QueueStatus] 本轮队列快照收齐, queues={}", event.getListItems());
    }
}
