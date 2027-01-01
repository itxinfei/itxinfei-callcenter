package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.dbs.entity.realtime.CallRecordTranscriptDO;
import com.itxinfei.callcenter.aster.service.IRecordTranscriptService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 录音转写补偿定时任务。
 *
 * <p>实时链路（录音回写成功 → {@code trigger}）在进程重启、线程池拒绝、ASR 临时故障时会漏掉转写，
 * 这里定期把失败/待转写且未超重试上限的记录重新送一次。间隔与上限见
 * {@code itxinfei-callcenter.transcript.compensate.*} 配置，默认 5 分钟扫一次、最多自动重试 3 次。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RecordTranscriptCompensateScheduler {

    private final IRecordTranscriptService recordTranscriptService;

    /**
     * 定时补偿扫描。首次延迟 60 秒，等数据库与 AMI 连接就绪；单实例部署，多实例时同一批记录会被各实例重复触发，
     * 转写服务内部按「已成功跳过」幂等，最坏是多花一次查询，不会重复扣 ASR 额度。
     */
    @Scheduled(fixedDelayString = "${itxinfei-callcenter.transcript.compensate.fixed-delay-ms:300000}",
            initialDelayString = "${itxinfei-callcenter.transcript.compensate.initial-delay-ms:60000}")
    @SchedulerLock(name = "RecordTranscriptCompensateScheduler#compensate")
    public void compensate() {
        try {
            // 只查不发：逐条调 trigger 必须跨 bean，Spring 代理才会让 @Async 生效；
            // 若把触发写回 Service 内部（自调用），转写会退回本调度线程同步执行，阻塞外呼调度。
            List<CallRecordTranscriptDO> rows = recordTranscriptService.listCompensable();
            if (rows.isEmpty()) {
                return;
            }
            int triggered = 0;
            for (CallRecordTranscriptDO row : rows) {
                try {
                    recordTranscriptService.trigger(Long.valueOf(row.getCallId()), Long.valueOf(row.getFileId()));
                    triggered++;
                } catch (Exception e) {
                    log.warn("[Transcript] 补偿触发单条失败==>>callId={}, error={}", row.getCallId(), e.getMessage());
                }
            }
            log.info("[Transcript] 补偿扫描==>>命中={}, 触发={}", rows.size(), triggered);
        } catch (Exception e) {
            log.error("[Transcript] 补偿扫描异常", e);
        }
    }
}
