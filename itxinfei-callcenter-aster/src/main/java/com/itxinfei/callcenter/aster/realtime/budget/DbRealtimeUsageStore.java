package com.itxinfei.callcenter.aster.realtime.budget;

import com.itxinfei.callcenter.aster.dbs.dao.budget.mapper.RealtimeUsageMapper;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * 额度用量的数据库实现：读走同步查询，写走单线程异步，绝不阻塞媒体线程
 * <br/>
 * 读只在"某智能体某日第一次判定额度"时发生一次，几毫秒，可以同步；
 * 写发生在挂机时，为了不拖慢挂机流程丢进一个守护线程慢慢写，
 * 写失败只打 WARN —— 内存里的数还在，本进程内止损照旧有效。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
public class DbRealtimeUsageStore implements RealtimeUsageStore {

    private final RealtimeUsageMapper mapper;

    /** 单线程写队列：挂机写库只有一行，串行足够，也免了并发 upsert 撞锁 */
    private final ExecutorService writer = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "realtime-quota-writer");
        thread.setDaemon(true);
        return thread;
    });

    @Autowired
    public DbRealtimeUsageStore(RealtimeUsageMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public long secondsOf(Long agentId, LocalDate date) {
        try {
            Long used = mapper.findSeconds(bucketOf(agentId), date.toString());
            return used == null ? 0L : used;
        } catch (Exception e) {
            log.warn("[Quota] 读取历史用量失败，本次按 0 起算（内存计数仍生效）：{}", e.getMessage());
            return 0L;
        }
    }

    @Override
    public void addSeconds(Long agentId, LocalDate date, long seconds) {
        if (seconds <= 0) {
            return;
        }
        final long bucket = bucketOf(agentId);
        final String day = date.toString();
        try {
            writer.execute(() -> {
                try {
                    mapper.accumulate(bucket, day, seconds);
                } catch (Exception e) {
                    log.warn("[Quota] 额度落库失败（内存计数仍生效，仅影响跨重启对账）：{}", e.getMessage());
                }
            });
        } catch (RejectedExecutionException e) {
            log.warn("[Quota] 写队列已关闭，跳过落库：agent={}, {}s", bucket, seconds);
        }
    }

    @Override
    public void addTokens(Long agentId, LocalDate date, long promptTokens, long completionTokens,
                          BigDecimal cost) {
        if (promptTokens <= 0 && completionTokens <= 0) {
            return;
        }
        final long bucket = bucketOf(agentId);
        final String day = date.toString();
        final long prompt = Math.max(0L, promptTokens);
        final long completion = Math.max(0L, completionTokens);
        final BigDecimal money = cost == null ? BigDecimal.ZERO : cost;
        try {
            writer.execute(() -> {
                try {
                    mapper.accumulateTokens(bucket, day, prompt, completion, money);
                } catch (Exception e) {
                    log.warn("[Quota] token 用量落库失败（不影响闸门，仅影响成本报表）：{}", e.getMessage());
                }
            });
        } catch (RejectedExecutionException e) {
            log.warn("[Quota] 写队列已关闭，跳过 token 落库：agent={}, in={}, out={}", bucket, prompt, completion);
        }
    }

    @PreDestroy
    public void shutdown() {
        writer.shutdown();
    }
    private long bucketOf(Long agentId) {
        return agentId == null ? 0L : agentId;
    }
}
