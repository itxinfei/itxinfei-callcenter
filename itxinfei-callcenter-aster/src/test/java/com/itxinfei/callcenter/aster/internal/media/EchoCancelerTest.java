package com.itxinfei.callcenter.aster.internal.media;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 回声消除器合成信号验证：
 * 构造“下行参考 + 延迟回采 + 低噪”的上行帧，确认对消后残留能量显著低于回波能量。
 *
 * @author itxinfei（心飞为你飞）
 */
class EchoCancelerTest {

    private static final int SAMPLE_RATE = 8000;
    private static final int FRAME_SAMPLES = 160;
    /** 真实回波时延 52ms（416 样本），故意与默认 40ms 不同，验证自动校准 */
    private static final int ECHO_DELAY_MS = 52;
    /** 回波耦合系数 */
    private static final double ECHO_GAIN = 0.3;

    @Test
    void suppressesDelayedEchoAndCalibratesDelay() {
        Random random = new Random(20261204L);
        // 类语音参考：三个正弦叠加 + 缓慢幅度调制，避免纯音导致相关峰模糊
        double[] carrier = new double[SAMPLE_RATE];
        for (int i = 0; i < carrier.length; i++) {
            double t = i / (double) SAMPLE_RATE;
            double envelope = 0.55 + 0.45 * Math.sin(2 * Math.PI * 2.3 * t);
            carrier[i] = envelope * (Math.sin(2 * Math.PI * 320 * t)
                    + 0.6 * Math.sin(2 * Math.PI * 640 * t)
                    + 0.4 * Math.sin(2 * Math.PI * 980 * t)) / 2.0;
        }

        EchoCanceler aec = new EchoCanceler(SAMPLE_RATE, 40, 128, 0.1f);
        int delaySamples = ECHO_DELAY_MS * SAMPLE_RATE / 1000;
        int totalFrames = 240;
        double echoEnergySum = 0d;
        double residualEnergySum = 0d;
        long echoCount = 0;
        long residualCount = 0;

        for (int f = 0; f < totalFrames; f++) {
            byte[] ref = pcmOf(carrier, f * FRAME_SAMPLES);
            aec.feedReference(ref);

            // 上行 = 回波 + 低噪（无用户语音，属于单讲场景）
            byte[] mic = new byte[FRAME_SAMPLES * 2];
            for (int i = 0; i < FRAME_SAMPLES; i++) {
                int idx = f * FRAME_SAMPLES + i - delaySamples;
                double echo = idx >= 0 ? carrier[idx % carrier.length] * ECHO_GAIN : 0d;
                double noise = (random.nextDouble() - 0.5) * 0.02;
                short v = (short) Math.round((echo + noise) * Short.MAX_VALUE);
                mic[i * 2] = (byte) (v & 0xFF);
                mic[i * 2 + 1] = (byte) ((v >> 8) & 0xFF);
                if (idx >= 0) {
                    echoEnergySum += echo * echo;
                    echoCount++;
                }
            }

            byte[] out = aec.process(mic);
            // 只统计校准窗口之后（前 40 帧）的稳态残留
            if (f >= 40) {
                for (int i = 0; i < FRAME_SAMPLES; i++) {
                    double v = ((out[i * 2] & 0xFF) | (out[i * 2 + 1] << 8)) / (double) Short.MAX_VALUE;
                    residualEnergySum += v * v;
                    residualCount++;
                }
            }
        }

        double echoRms = Math.sqrt(echoEnergySum / echoCount);
        double residualRms = Math.sqrt(residualEnergySum / residualCount);
        double attenuationDb = 20 * Math.log10(echoRms / Math.max(1e-12, residualRms));
        System.out.printf("[AEC-TEST] echoRms=%.5f residualRms=%.5f attenuation=%.1fdB calibratedDelay=%dms score=%.3f%n",
                echoRms, residualRms, attenuationDb,
                aec.getDelaySamples() * 1000 / SAMPLE_RATE, aec.getLastCorrScore());

        assertTrue(attenuationDb >= 8.0, "回声抑制不足 8dB, 实际=" + attenuationDb + "dB");
        assertTrue(Math.abs(aec.getDelaySamples() - delaySamples) <= 2 * SAMPLE_RATE / 1000,
                "自动校准时延偏离真实值过大: " + aec.getDelaySamples() * 1000 / SAMPLE_RATE + "ms");
    }

    private static byte[] pcmOf(double[] samples, int offset) {
        byte[] pcm = new byte[FRAME_SAMPLES * 2];
        for (int i = 0; i < FRAME_SAMPLES; i++) {
            short v = (short) Math.round(samples[(offset + i) % samples.length] * Short.MAX_VALUE * 0.5);
            pcm[i * 2] = (byte) (v & 0xFF);
            pcm[i * 2 + 1] = (byte) ((v >> 8) & 0xFF);
        }
        return pcm;
    }
}
