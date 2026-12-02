package com.qidiangk.xfhj.aster.realtime.archive;

import cn.hutool.core.util.StrUtil;
import com.qidiangk.xfhj.aster.dbs.dao.realtime.CallRealtimeTurnDao;
import com.qidiangk.xfhj.aster.dbs.entity.realtime.CallRealtimeTurnDO;
import com.qidiangk.xfhj.aster.realtime.intercept.RealtimeTurnInterceptor;
import com.qidiangk.xfhj.aster.realtime.intercept.TurnContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 轮次留档：每轮模型响应结束后写一行，供事后追溯与质检回放。
 *
 * <p>为什么单独一张表而不是复用 {@code call_info_detail}：后者按"碎消息"逐条存，看不出这是第几轮、
 * 模型整段应答是什么、有没有被客户打断。轮次级信息只能在这里补。</p>
 *
 * <p><b>线程约束</b>：回调运行在厂商模型的事件线程，绝不能阻塞音频流，所以写库统一交给单线程队列；
 * 队列满（异常高频）时丢弃并计数，宁可少留几行，也不能拖慢通话。</p>
 *
 * <p><b>未验证项</b>：本链路依赖真实实时通话（ASR/LLM key + Asterisk），本机无 AMI 与 key，
 * 无法端到端跑通；当前以单测覆盖字段口径与截断逻辑，真实落库待真机验收。</p>
 *
 * @author 心飞
 */
@Slf4j
@Component
public class RealtimeTurnRecorder implements RealtimeTurnInterceptor {

    /** TurnContext 属性键：通话 UniqueID，由会话装配时注入（取 support.getUniqueId()） */
    public static final String ATTR_LINKED_ID = "xfhj.turn.linkedId";

    /** 拦截器顺序：排最后，拿到的是本轮最终文本（业务拦截器可能改写/清空） */
    private static final int ORDER_LAST = 999;

    private static final int MAX_USER_TEXT = 2000;
    private static final int MAX_BOT_TEXT = 4000;
    private static final int QUEUE_CAPACITY = 10_000;

    private final CallRealtimeTurnDao turnDao;
    private final ExecutorService writer;
    private final AtomicLong dropped = new AtomicLong();

    public RealtimeTurnRecorder(CallRealtimeTurnDao turnDao) {
        this.turnDao = turnDao;
        this.writer = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
                new LinkedBlockingQueue<>(QUEUE_CAPACITY),
                runnable -> {
                    Thread thread = new Thread(runnable, "realtime-turn-writer");
                    thread.setDaemon(true);
                    return thread;
                });
    }

    @Override
    public int order() {
        return ORDER_LAST;
    }

    @Override
    public void afterTurn(TurnContext context) {
        if (context == null) {
            return;
        }
        String userText = StrUtil.nullToEmpty(context.getUserText());
        String botText = StrUtil.nullToEmpty(context.getBotText());
        // 两边都没内容的轮次（纯打断、无文本引导）不留，避免刷出一堆空行
        if (userText.isEmpty() && botText.isEmpty()) {
            return;
        }
        CallRealtimeTurnDO entity = new CallRealtimeTurnDO()
                .setAgentId(context.getConfig() == null ? null : context.getConfig().getAgentId())
                .setLinkedId(context.attr(ATTR_LINKED_ID))
                .setChannelName(context.getChannelName())
                .setSeq(seqOf(context))
                .setUserText(truncate(userText, MAX_USER_TEXT))
                .setBotText(truncate(botText, MAX_BOT_TEXT))
                .setInterrupted(context.isInterrupted());
        try {
            writer.execute(() -> saveQuietly(entity));
        } catch (Exception e) {
            dropped.incrementAndGet();
            log.warn("[Realtime-Turn] 留档任务被丢弃, channel={}, dropped={}",
                    context.getChannelName(), dropped.get());
        }
    }

    /**
     * 按字符截断到列上限：表里是 varchar(n)（utf8mb4 按字符计），超长再写会直接报错整条回写失败。
     */
    private String truncate(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max);
    }

    private int seqOf(TurnContext context) {
        AtomicLong seq = context.getTurnSeq();
        long value = seq == null ? 1L : seq.get();
        return value <= 0L ? 1 : (int) Math.min(value, Integer.MAX_VALUE);
    }

    private void saveQuietly(CallRealtimeTurnDO entity) {
        try {
            turnDao.save(entity);
        } catch (Exception e) {
            log.warn("[Realtime-Turn] 轮次留档写库失败, channel={}, seq={}: {}",
                    entity.getChannelName(), entity.getSeq(), e.getMessage());
        }
    }

    /**
     * 队列积压被丢弃的条数，只给日志用（异常高频时的可观测信号）。
     */
    public long droppedCount() {
        return dropped.get();
    }

    @PreDestroy
    public void shutdown() {
        writer.shutdown();
        try {
            if (!writer.awaitTermination(5, TimeUnit.SECONDS)) {
                writer.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            writer.shutdownNow();
        }
    }
}
