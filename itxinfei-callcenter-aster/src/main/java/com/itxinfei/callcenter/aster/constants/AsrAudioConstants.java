package com.itxinfei.callcenter.aster.constants;

/**
 * ASR 音频流常量：上行分包大小与打断/收尾时序。
 * 集中定义避免各厂商客户端各写一份魔法值。
 */
public interface AsrAudioConstants {

    /**
     * 上行音频分片字节数：16kHz / 16bit / 单声道下约 100ms 一帧
     */
    int UPLINK_CHUNK_BYTES = 3200;

    /**
     * 打断监控轮询间隔（毫秒）：识别到说话即停播放的判定粒度
     */
    long INTERRUPT_POLL_INTERVAL_MS = 20L;

    /**
     * 挂机后清理延迟（毫秒）：等待媒体/通道资源释放后再清会话
     */
    long HANGUP_CLEANUP_DELAY_MS = 500L;

}
