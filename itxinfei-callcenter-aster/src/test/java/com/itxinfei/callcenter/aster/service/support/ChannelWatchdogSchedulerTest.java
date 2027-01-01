package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.config.CallcenterWatchdogProperties;
import com.itxinfei.callcenter.aster.pojo.vo.call.CallControlCallVO;
import com.itxinfei.callcenter.aster.service.ICallControlService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 通道看门狗回收口径：最长存活、振铃未接超时、单次上限与容错。
 *
 * @author itxinfei（心飞为你飞）
 */
@ExtendWith(MockitoExtension.class)
class ChannelWatchdogSchedulerTest {

    @Mock
    private ICallControlService callControlService;

    private static CallControlCallVO call(String callId, LocalDateTime createdAt, LocalDateTime answeredAt) {
        CallControlCallVO vo = new CallControlCallVO();
        vo.setCallId(callId);
        vo.setSeatNo("8001");
        vo.setStatus("RINGING");
        vo.setCreatedAt(createdAt);
        vo.setAnsweredAt(answeredAt);
        return vo;
    }

    private CallcenterWatchdogProperties props() {
        CallcenterWatchdogProperties properties = new CallcenterWatchdogProperties();
        properties.setMaxLifetimeMinutes(240);
        properties.setUnansweredTimeoutSeconds(120);
        properties.setBatchLimit(20);
        return properties;
    }

    @Test
    void hangsUpChannelExceedingMaxLifetime() {
        LocalDateTime now = LocalDateTime.now();
        when(callControlService.calls(false)).thenReturn(List.of(
                call("c-over-lifetime", now.minusHours(5), now.minusHours(4))));
        new ChannelWatchdogScheduler(callControlService, props()).sweep();

        verify(callControlService).hangup(eq("c-over-lifetime"), any());
    }

    @Test
    void hangsUpLongUnansweredRingButKeepsFreshOne() {
        LocalDateTime now = LocalDateTime.now();
        when(callControlService.calls(false)).thenReturn(List.of(
                call("c-unanswered-old", now.minusSeconds(200), null),
                call("c-fresh-ring", now.minusSeconds(30), null),
                // 已接通且时间很久的会议不应被「未接」规则误杀
                call("c-answered-old", now.minusHours(6), now.minusHours(5))));

        new ChannelWatchdogScheduler(callControlService, props()).sweep();

        verify(callControlService).hangup(eq("c-unanswered-old"), any());
        verify(callControlService).hangup(eq("c-answered-old"), any());
        verify(callControlService, never()).hangup(eq("c-fresh-ring"), any());
    }

    @Test
    void respectsBatchLimitPerSweep() {
        LocalDateTime now = LocalDateTime.now();
        CallControlCallVO first = call("c-1", now.minusHours(5), null);
        CallControlCallVO second = call("c-2", now.minusHours(5), null);
        CallControlCallVO third = call("c-3", now.minusHours(5), null);
        when(callControlService.calls(false)).thenReturn(List.of(first, second, third));

        CallcenterWatchdogProperties properties = props();
        properties.setBatchLimit(2);
        new ChannelWatchdogScheduler(callControlService, properties).sweep();

        verify(callControlService, times(2)).hangup(any(), any());
        verify(callControlService, never()).hangup(eq("c-3"), any());
    }

    @Test
    void keepsSweepingWhenHangupFails() {
        LocalDateTime now = LocalDateTime.now();
        when(callControlService.calls(false)).thenReturn(List.of(
                call("c-bad", now.minusHours(5), null),
                call("c-good", now.minusHours(5), null)));
        org.mockito.Mockito.doThrow(new IllegalStateException("asterisk down"))
                .when(callControlService).hangup(eq("c-bad"), any());

        new ChannelWatchdogScheduler(callControlService, props()).sweep();

        verify(callControlService).hangup(eq("c-good"), any());
    }

    @Test
    void countsSweptChannelsAndHangupFailures() {
        LocalDateTime now = LocalDateTime.now();
        when(callControlService.calls(false)).thenReturn(List.of(
                call("c-bad", now.minusHours(5), null),
                call("c-good", now.minusHours(5), null)));
        org.mockito.Mockito.doThrow(new IllegalStateException("asterisk down"))
                .when(callControlService).hangup(eq("c-bad"), any());

        ChannelWatchdogScheduler scheduler = new ChannelWatchdogScheduler(callControlService, props());
        scheduler.sweep();

        org.junit.jupiter.api.Assertions.assertEquals(2L, scheduler.getSweptChannels(),
                "两路悬挂通道都命中回收口径");
        org.junit.jupiter.api.Assertions.assertEquals(1L, scheduler.getHangupFailures(),
                "只有 c-bad 挂断抛异常，失败数应为 1");
    }

    @Test
    void doesNotCountHealthyChannels() {
        LocalDateTime now = LocalDateTime.now();
        when(callControlService.calls(false)).thenReturn(List.of(
                call("c-fresh", now.minusSeconds(30), null)));

        ChannelWatchdogScheduler scheduler = new ChannelWatchdogScheduler(callControlService, props());
        scheduler.sweep();

        org.junit.jupiter.api.Assertions.assertEquals(0L, scheduler.getSweptChannels());
        org.junit.jupiter.api.Assertions.assertEquals(0L, scheduler.getHangupFailures());
    }
}
