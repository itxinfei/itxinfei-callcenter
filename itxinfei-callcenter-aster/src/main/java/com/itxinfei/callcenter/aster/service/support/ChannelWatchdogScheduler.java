package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.config.CallcenterWatchdogProperties;
import com.itxinfei.callcenter.aster.pojo.vo.call.CallControlCallVO;
import com.itxinfei.callcenter.aster.service.ICallControlService;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 通道看门狗：回收悬挂通道。
 *
 * <p>两类场景：①转接/会议残留、AMI 事件丢失后通话实际已结束但注册表还挂着，
 * 由 {@code max-lifetime-minutes} 兜底强制挂断；②外呼久不接、呼入无人接听，
 * 振铃超过 {@code unanswered-timeout-seconds} 即回收，释放中继线路。</p>
 *
 * <p>数据来源是呼叫控制的内存登记表（{@link ICallControlService#calls(boolean)}），
 * 覆盖经服务端发起/接管的通道；单次最多处理 {@code batch-limit} 路，
 * 挂断失败只记日志，不影响后续扫描。</p>
 *
 * @author itxinfei
 */
@Slf4j
@Component
public class ChannelWatchdogScheduler {

    private final ICallControlService callControlService;
    private final CallcenterWatchdogProperties properties;

    public ChannelWatchdogScheduler(ICallControlService callControlService,
                                    CallcenterWatchdogProperties properties) {
        this.callControlService = callControlService;
        this.properties = properties;
    }

    /**
     * 每 60 秒扫一次（可用 itxinfei-callcenter.watchdog.check-interval-ms 覆盖）。
     */
    @Scheduled(fixedDelayString = "${itxinfei-callcenter.watchdog.check-interval-ms:60000}",
            initialDelayString = "${itxinfei-callcenter.watchdog.initial-delay-ms:120000}")
    @SchedulerLock(name = "ChannelWatchdogScheduler#sweep")
    public void sweep() {
        try {
            List<CallControlCallVO> calls = callControlService.calls(false);
            if (calls == null || calls.isEmpty()) {
                return;
            }
            LocalDateTime now = LocalDateTime.now();
            int handled = 0;
            for (CallControlCallVO call : calls) {
                if (handled >= properties.getBatchLimit()) {
                    break;
                }
                if (call.getEndedAt() != null || call.getCreatedAt() == null) {
                    continue;
                }
                long lifetimeSec = Duration.between(call.getCreatedAt(), now).getSeconds();
                boolean overLifetime = lifetimeSec > properties.getMaxLifetimeMinutes() * 60L;
                boolean unansweredTooLong = call.getAnsweredAt() == null
                        && lifetimeSec > properties.getUnansweredTimeoutSeconds();
                if (!overLifetime && !unansweredTooLong) {
                    continue;
                }
                handled++;
                String reason = overLifetime ? "超过最长存活" : "超时可接未接";
                log.warn("[通道看门狗] 回收悬挂通道 callId={}, seatNo={}, status={}, 存活{}s, 原因={}",
                        call.getCallId(), call.getSeatNo(), call.getStatus(), lifetimeSec, reason);
                try {
                    callControlService.hangup(call.getCallId(), null);
                } catch (Exception e) {
                    log.error("[通道看门狗] 挂断失败 callId={}", call.getCallId(), e);
                }
            }
        } catch (Exception e) {
            log.error("[通道看门狗] 扫描异常", e);
        }
    }
}
