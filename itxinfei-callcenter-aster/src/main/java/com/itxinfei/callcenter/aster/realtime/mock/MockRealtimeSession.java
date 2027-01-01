package com.itxinfei.callcenter.aster.realtime.mock;

import com.itxinfei.callcenter.aster.realtime.model.RealtimeModelSession;
import com.itxinfei.callcenter.aster.realtime.model.RealtimeSessionConfig;
import com.itxinfei.callcenter.aster.realtime.model.RealtimeSessionListener;
import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * 压测用实时模型会话替身
 * <br/>
 * 行为约定（尽量贴近真实模型，便于压出真实的媒体层开销）：
 * <ul>
 *   <li>{@link #appendAudio} 按 20ms 一帧计数，累计约 2 秒用户音频后触发一轮响应</li>
 *   <li>每轮响应以 20ms 节奏向下推 1 秒 24kHz 单声道 PCM（440Hz 单音），走真实的 {@code onBotAudio} 路径</li>
 *   <li>推流跑在虚拟线程上，与真实适配器的 WebSocket 读线程模型对齐</li>
 *   <li>{@link #cancelResponse} 立即停止推流并回调 {@code onResponseDone(true)}，模拟打断</li>
 * </ul>
 * 它不解析语义，只保证"有稳定的下行音频流"，用于测 AudioPacer、缓冲水位与每路线程开销。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
public class MockRealtimeSession implements RealtimeModelSession {

    /** 每帧音频时长（毫秒），与 RTP ptime 一致 */
    private static final int FRAME_MS = 20;

    /** 累计多少帧用户音频触发一轮响应（100 帧 ≈ 2 秒） */
    private static final int FRAMES_PER_TURN = 100;

    /** 单轮响应时长（毫秒） */
    private static final int RESPONSE_MS = 1000;

    private final RealtimeSessionConfig config;
    private final RealtimeSessionListener listener;
    private final int outputRate;
    private final byte[] tone;

    private final AtomicInteger inboundFrames = new AtomicInteger(0);

    private volatile boolean closed = false;
    private volatile boolean speaking = false;

    public MockRealtimeSession(RealtimeSessionConfig config, RealtimeSessionListener listener, int outputRate) {
        this.config = config;
        this.listener = listener;
        this.outputRate = outputRate;
        this.tone = buildTone(outputRate);
    }

    @Override
    public void connect() {
        if (closed) {
            throw new IllegalStateException("会话已关闭");
        }
        listener.onSessionConfigured(outputRate);
        if (config != null && config.hasGreeting()) {
            // 有开场语时，真实模型会立即起播，这里同样起一轮
            triggerResponse();
        }
    }

    @Override
    public void appendAudio(byte[] pcm) {
        if (closed || pcm == null || pcm.length == 0) {
            return;
        }
        if (inboundFrames.incrementAndGet() % FRAMES_PER_TURN == 0 && !speaking) {
            // 模拟服务端 VAD：用户说完一段，模型起一轮响应
            listener.onUserSpeechStopped();
            triggerResponse();
        }
    }

    @Override
    public void cancelResponse() {
        if (!speaking) {
            return;
        }
        speaking = false;
        listener.onResponseDone(true);
    }

    @Override
    public void speakText(String text) {
        triggerResponse();
    }

    @Override
    public void speakInstruction(String instruction) {
        triggerResponse();
    }

    @Override
    public void startConversation() {
        triggerResponse();
    }

    @Override
    public boolean isClosed() {
        return closed;
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        speaking = false;
        listener.onClosed(1000, "mock closed");
    }

    /** 起一轮响应，已有响应在播时不重复起 */
    private void triggerResponse() {
        if (closed || speaking) {
            return;
        }
        speaking = true;
        Thread.ofVirtual().name("mock-realtime-", 0).start(this::streamResponse);
    }

    /** 按 20ms 节奏向下推单轮响应音频 */
    private void streamResponse() {
        int bytesPerFrame = outputRate * 2 * FRAME_MS / 1000;
        int frames = RESPONSE_MS / FRAME_MS;
        try {
            listener.onResponseCreated();
            byte[] chunk = new byte[bytesPerFrame];
            for (int i = 0; i < frames; i++) {
                if (closed || !speaking) {
                    return;
                }
                copyWrap(tone, (i * bytesPerFrame) % tone.length, chunk);
                listener.onBotAudio(chunk);
                Thread.sleep(FRAME_MS);
            }
            if (!closed && speaking) {
                listener.onBotAudioDone();
                listener.onResponseDone(false);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.warn("[Mock] 推流异常: {}", e.getMessage());
            listener.onError("mock 推流异常: " + e.getMessage());
        } finally {
            speaking = false;
        }
    }

    /** 生成 1 秒 440Hz 单音 PCM（16bit 小端单声道），供每路复用（只读） */
    private static byte[] buildTone(int rate) {
        byte[] buf = new byte[rate * 2];
        for (int i = 0; i < rate; i++) {
            short v = (short) (Math.sin(2 * Math.PI * 440 * i / rate) * 8000);
            buf[i * 2] = (byte) (v & 0xFF);
            buf[i * 2 + 1] = (byte) ((v >> 8) & 0xFF);
        }
        return buf;
    }

    /** 从环形源循环拷贝，避免越界 */
    private static void copyWrap(byte[] src, int offset, byte[] dst) {
        int remain = dst.length;
        int pos = 0;
        int off = offset;
        while (remain > 0) {
            int n = Math.min(remain, src.length - off);
            System.arraycopy(src, off, dst, pos, n);
            pos += n;
            remain -= n;
            off = 0;
        }
    }
}
