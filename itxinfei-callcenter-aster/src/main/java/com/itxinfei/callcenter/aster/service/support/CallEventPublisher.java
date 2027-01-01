package com.itxinfei.callcenter.aster.service.support;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 呼叫事件发布器：把业务事件丢给 {@link WebhookDispatcher} 异步外推。
 *
 * <p>发布永远不抛异常——事件推送是旁路，不能拖垮 AMI 处理、落库或呼叫控制。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CallEventPublisher {

    private final WebhookDispatcher webhookDispatcher;

    /**
     * 发布一个呼叫事件，租户取当前线程上下文，取不到时按默认租户处理。
     */
    public void publish(String eventType, Object data) {
        publish(eventType, null, data);
    }

    /**
     * 发布一个呼叫事件，并显式指定租户。
     *
     * @param eventType 事件编码，见 {@code WebhookEventEnum}
     * @param tenantCode 租户编码，为空时按当前上下文或默认租户处理
     * @param data      业务数据，会被序列化成 payload.data
     */
    public void publish(String eventType, String tenantCode, Object data) {
        try {
            webhookDispatcher.submit(eventType, tenantCode, data);
        } catch (Exception exception) {
            log.warn("[Webhook] 事件发布失败 event={}: {}", eventType, exception.getMessage());
        }
    }
}
