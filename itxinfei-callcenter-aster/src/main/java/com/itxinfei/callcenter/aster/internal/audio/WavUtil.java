package com.itxinfei.callcenter.aster.internal.audio;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * WAV 封装：把 TTS 合成的 PCM 裸流（16bit 单声道小端）封成 Asterisk 能直接播放的 wav。
 *
 * <p>为什么不用厂商返回的现成格式：离线合成默认出 PCM 裸流，没有容器头，
 * Asterisk 的 playback 只认带头的 wav/mp3 等容器，直接写裸流会变成噪音。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
public final class WavUtil {

    private static final int BITS_PER_SAMPLE = 16;
    private static final int CHANNELS = 1;

    private WavUtil() {
    }

    /**
     * PCM 裸流封 wav。
     *
     * @param pcm         16bit 单声道小端 PCM 数据
     * @param sampleRate  采样率（Hz），如 8000 / 16000
     * @return 完整 wav 文件字节
     */
    public static byte[] pcmToWav(byte[] pcm, int sampleRate) {
        if (pcm == null || pcm.length == 0) {
            throw new IllegalArgumentException("PCM 数据为空");
        }
        if (sampleRate <= 0) {
            throw new IllegalArgumentException("采样率必须大于 0");
        }

        int dataLen = pcm.length;
        int byteRate = sampleRate * CHANNELS * BITS_PER_SAMPLE / 8;
        int blockAlign = CHANNELS * BITS_PER_SAMPLE / 8;

        ByteArrayOutputStream out = new ByteArrayOutputStream(44 + dataLen);
        writeAscii(out, "RIFF");
        writeIntLE(out, 36 + dataLen);
        writeAscii(out, "WAVE");
        writeAscii(out, "fmt ");
        writeIntLE(out, 16);
        writeShortLE(out, 1);
        writeShortLE(out, CHANNELS);
        writeIntLE(out, sampleRate);
        writeIntLE(out, byteRate);
        writeShortLE(out, blockAlign);
        writeShortLE(out, BITS_PER_SAMPLE);
        writeAscii(out, "data");
        writeIntLE(out, dataLen);
        out.write(pcm, 0, dataLen);
        return out.toByteArray();
    }

    /**
     * 按采样率估算音频时长（毫秒）。用于语音库 duration 字段展示。
     */
    public static int durationMs(int pcmBytes, int sampleRate) {
        if (sampleRate <= 0) {
            return 0;
        }
        return (int) (pcmBytes * 1000L / (sampleRate * CHANNELS * BITS_PER_SAMPLE / 8));
    }

    private static void writeAscii(ByteArrayOutputStream out, String text) {
        for (byte b : text.getBytes(java.nio.charset.StandardCharsets.US_ASCII)) {
            out.write(b);
        }
    }

    private static void writeIntLE(ByteArrayOutputStream out, int value) {
        byte[] bytes = toLeBytes(value);
        out.write(bytes, 0, bytes.length);
    }

    private static void writeShortLE(ByteArrayOutputStream out, int value) {
        byte[] bytes = new byte[Short.BYTES];
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).putShort((short) value);
        out.write(bytes, 0, bytes.length);
    }

    private static byte[] toLeBytes(int value) {
        return new byte[]{
                (byte) (value & 0xFF),
                (byte) ((value >> 8) & 0xFF),
                (byte) ((value >> 16) & 0xFF),
                (byte) ((value >> 24) & 0xFF)
        };
    }
}
