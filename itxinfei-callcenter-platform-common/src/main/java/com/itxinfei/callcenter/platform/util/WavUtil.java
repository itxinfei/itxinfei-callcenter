package com.itxinfei.callcenter.platform.util;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * WAV 封装工具
 * <br/>
 * 将纯 PCM 原始字节流（无文件头）封装为标准 WAV 数据（44 字节 RIFF/fmt 头 + PCM 数据），
 * 采样率、位深（16bit）、声道数（单声道）与输入 PCM 保持一致。
 * <br/>
 * 框架层 WavWriter 面向文件流式落盘、
 * {@code WavStreamWriter} 面向管道流（占位头，不回写真实长度），均不适用于
 * “内存 byte[] 一次性封装后上传留档”的场景，故基于 JDK 标准 {@link AudioSystem}
 * 生成带真实数据长度的 WAV 头。
 *
 * @author itxinfei（心飞为你飞）
 */
public class WavUtil {

    private WavUtil() {
    }

    /**
     * 数据是否已带 WAV 头（RIFF 魔数开头），用于避免二次封装
     * （如 MixMonitor 生成的录音文件、已封装的模型下行音频）
     */
    public static boolean isWav(byte[] data) {
        return data != null && data.length > 12
                && data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F';
    }

    /**
     * 将 16 位单声道 PCM 原始数据封装为 WAV 字节数组
     *
     * @param pcm        PCM 原始字节（无文件头）
     * @param sampleRate 采样率（如 8000、16000、24000）
     * @return 带标准 RIFF/fmt 头的 WAV 数据；入参为空时原样返回
     */
    public static byte[] wrapPcm(byte[] pcm, int sampleRate) {
        if (pcm == null || pcm.length == 0) {
            return pcm;
        }
        // 16bit、单声道、有符号、小端，与电话侧 PCM 留档格式一致
        AudioFormat format = new AudioFormat(sampleRate, 16, 1, true, false);
        try (AudioInputStream in = new AudioInputStream(new ByteArrayInputStream(pcm), format, pcm.length / format.getFrameSize());
             ByteArrayOutputStream out = new ByteArrayOutputStream(pcm.length + 44)) {
            AudioSystem.write(in, AudioFileFormat.Type.WAVE, out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("PCM 封装 WAV 失败, sampleRate=" + sampleRate, e);
        }
    }
}
