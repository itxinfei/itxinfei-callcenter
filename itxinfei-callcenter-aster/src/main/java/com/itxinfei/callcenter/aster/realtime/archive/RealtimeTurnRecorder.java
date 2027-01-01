package com.itxinfei.callcenter.aster.realtime.archive;

import cn.hutool.core.util.StrUtil;
import com.itxinfei.callcenter.aster.dbs.dao.realtime.CallRealtimeTurnDao;
import com.itxinfei.callcenter.aster.dbs.entity.realtime.CallRealtimeTurnDO;
import com.itxinfei.callcenter.aster.internal.media.PcmResampler;
import com.itxinfei.callcenter.aster.realtime.intercept.RealtimeTurnInterceptor;
import com.itxinfei.callcenter.aster.realtime.intercept.TurnContext;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.WavUtil;
import com.itxinfei.callcenter.resource.api.feign.FileClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;

import java.io.ByteArrayOutputStream;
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
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
public class RealtimeTurnRecorder implements RealtimeTurnInterceptor {

    /** TurnContext 属性键：通话 UniqueID，由会话装配时注入（取 support.getUniqueId()） */
    public static final String ATTR_LINKED_ID = "itxinfei-callcenter.turn.linkedId";

    /** TurnContext 属性键：模型音频采样率（由会话在模型音频留档到达时写入） */
    public static final String ATTR_BOT_SAMPLE_RATE = "itxinfei-callcenter.turn.botSampleRate";

    /** 双向音频合成时的间隔（样本，8kHz 下 160 = 200ms），避免两端首尾粘在一起 */
    private static final int GAP_SAMPLES = 160;

    /** 拦截器顺序：排最后，拿到的是本轮最终文本（业务拦截器可能改写/清空） */
    private static final int ORDER_LAST = 999;

    private static final int MAX_USER_TEXT = 2000;
    private static final int MAX_BOT_TEXT = 4000;
    private static final int QUEUE_CAPACITY = 10_000;

    private final CallRealtimeTurnDao turnDao;
    private final FileClient fileClient;
    private final ExecutorService writer;
    private final AtomicLong dropped = new AtomicLong();

    public RealtimeTurnRecorder(CallRealtimeTurnDao turnDao, FileClient fileClient) {
        this.turnDao = turnDao;
        this.fileClient = fileClient;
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
        // 音频与文本分开处理：合成/上传失败不能拖丢文本行
        byte[] wav = buildTurnWav(context);
        String fileName = turnFileName(entity.getLinkedId(), entity.getSeq());
        try {
            writer.execute(() -> saveQuietly(entity, wav, fileName));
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

    /**
     * 把本轮双向音频合成一条 8kHz WAV：用户语音 + 200ms 间隔 + 模型应答（重采样到 8k）。
     * 没有任何可留档音频时返回 null（纯文本轮次）。
     */
    private byte[] buildTurnWav(TurnContext context) {
        byte[] userAudio = context.getUserAudio();
        byte[] botAudio = context.getBotAudio();
        if (isEmptyPcm(userAudio) && isEmptyPcm(botAudio)) {
            return null;
        }
        byte[] bot8k = botAudio;
        int botRate = botRateOf(context);
        if (!isEmptyPcm(botAudio) && botRate > 0 && botRate != 8000) {
            bot8k = new PcmResampler(botRate, 8000).process(botAudio, 0, botAudio.length);
        }
        ByteArrayOutputStream mixed = new ByteArrayOutputStream();
        writePcm(mixed, userAudio);
        if (!isEmptyPcm(userAudio) && !isEmptyPcm(bot8k)) {
            byte[] gap = new byte[GAP_SAMPLES * 2];
            mixed.write(gap, 0, gap.length);
        }
        writePcm(mixed, bot8k);
        return WavUtil.wrapPcm(mixed.toByteArray(), 8000);
    }

    private static boolean isEmptyPcm(byte[] pcm) {
        return pcm == null || pcm.length == 0;
    }

    private static void writePcm(ByteArrayOutputStream out, byte[] pcm) {
        if (!isEmptyPcm(pcm)) {
            out.write(pcm, 0, pcm.length);
        }
    }

    /** 模型音频采样率：会话在留档到达时写入，缺省按 8k 处理（此时不需重采样） */
    private int botRateOf(TurnContext context) {
        Integer rate = context.attr(ATTR_BOT_SAMPLE_RATE);
        return rate == null ? 8000 : rate;
    }

    private static String turnFileName(String linkedId, Integer seq) {
        String safeLinkedId = StrUtil.blankToDefault(linkedId, "unknown").replaceAll("[^a-zA-Z0-9_-]", "_");
        return "turn_" + safeLinkedId + "_" + seq + ".wav";
    }

    private void saveQuietly(CallRealtimeTurnDO entity, byte[] wav, String fileName) {
        if (wav != null && wav.length > 0) {
            try {
                R<Long> uploaded = fileClient.uploadByte(wav, fileName);
                if (uploaded != null && uploaded.isStatus() && uploaded.getData() != null) {
                    entity.setFileId(uploaded.getData());
                } else {
                    log.warn("[Realtime-Turn] 轮次音频上传失败, file={}, resp={}", fileName, uploaded);
                }
            } catch (Exception e) {
                log.warn("[Realtime-Turn] 轮次音频上传异常, file={}: {}", fileName, e.getMessage());
            }
        }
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
