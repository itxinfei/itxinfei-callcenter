package com.itxinfei.callcenter.aster.internal.media;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

/**
 * 软件回声消除器（AEC，8kHz / 16bit / 单声道 PCM）
 * <br/>
 * 电话侧上行帧里混着本机下行播放经话机喇叭回采的回声：AudioSocket 是全双工裸流，
 * Asterisk 只做透传，不会替我们抵消自己发出去的音频。本类用一份“下行参考信号”
 * 做自适应对消：
 * <ul>
 *   <li>NLMS 横向滤波器：抽头数 {@code taps}，基准时延 {@code delayMs} 可由构造参数指定，
 *       运行期在“单讲”（有下行、上行接近静音）时按归一化互相关自动校准；</li>
 *   <li>双讲保护：上行能量明显大于参考能量时冻结系数更新，只用已收敛的滤波器对消，
 *       避免把用户自己的声音当作误差学进滤波器；</li>
 *   <li>输出限幅：对消结果仍按 int16 截断，异常发散时残留能量不溢出。</li>
 * </ul>
 * <b>边界</b>：只处理线性回声（喇叭→麦克风的直接耦合与早期反射），不含非线性失真与削波回声；
 * 实际通话效果依赖采样率一致（8k）与参考信号确实是发往通道的那一路。上线前请用真机试音确认。
 * <br/>
 * <b>线程安全</b>：下行参考由播放器发送线程写入，上行对消由媒体读取线程调用，全部方法 synchronized。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
public class EchoCanceler {

    /** 默认抽头数：8kHz 下 256 抽头 = 32ms 时域窗 */
    public static final int DEFAULT_TAPS = 256;
    /** 默认基准时延（ms）：话机声学往返 + 网络缓冲的经验起点，运行期会被自动校准覆盖 */
    public static final int DEFAULT_DELAY_MS = 40;
    /** 默认步长：NLMS 归一化步长，越小越稳、收敛越慢 */
    public static final float DEFAULT_STEP = 0.05f;

    /** 自动校准时延的搜索范围（ms） */
    private static final int CALIBRATE_MIN_DELAY_MS = 4;
    private static final int CALIBRATE_MAX_DELAY_MS = 128;
    /** 候选时延间隔（ms），8kHz 下 4ms = 32 样本 */
    private static final int CALIBRATE_STEP_MS = 4;
    /** 判定“单讲”的参考能量下限（防止纯噪声段误校准） */
    private static final double SINGLE_TALK_REF_ENERGY = 1e3;
    /** 判定“单讲”的上行/参考能量比上限 */
    private static final double SINGLE_TALK_RATIO = 0.35;
    /** 双讲保护阈值：上行能量超过参考能量该倍数即冻结系数 */
    private static final double DOUBLE_TALK_RATIO = 2.0;
    /** 判定“有下行参考”的归一化能量下限（参考向量为 ±1 浮点，平方和量级远小于 1） */
    private static final double ACTIVE_REF_ENERGY = 1e-7;
    /** 互相关得分下限，低于此值认为没找到可信回波路径 */
    private static final double CALIBRATE_CORR_THRESHOLD = 0.5;
    /** 连续确认次数，防抖 */
    private static final int CALIBRATE_CONFIRM_FRAMES = 3;
    /** 校准统计窗口（帧） */
    private static final int CALIBRATE_WINDOW_FRAMES = 20;

    private final int sampleRate;
    private final int taps;
    private final float step;
    private final int historySamples;
    private final short[] reference;

    /** 自适应系数 */
    private final float[] weights;
    /** 横向滤波器输入向量（复用，避免每帧分配） */
    private final float[] tapInput;

    /** 参考信号已写入样本总数 */
    private long fedSamples;
    /** 最近一次校准后的时延（样本） */
    @Getter
    private volatile int delaySamples;
    /** 最近一次校准得到的归一化互相关得分 */
    @Getter
    private volatile double lastCorrScore;
    /** 累计处理帧数（诊断用） */
    @Getter
    private long processedFrames;

    /**
     * @param sampleRate 采样率（当前媒体链路固定 8000）
     * @param delayMs    基准时延（ms）
     * @param taps       滤波器抽头数
     * @param step       NLMS 步长
     */
    public EchoCanceler(int sampleRate, int delayMs, int taps, float step) {
        this.sampleRate = sampleRate;
        this.taps = Math.max(16, taps);
        this.step = step <= 0 ? DEFAULT_STEP : step;
        this.delaySamples = Math.max(0, delayMs * sampleRate / 1000);
        // 环形参考缓冲：覆盖 最大搜索时延 + 抽头窗 + 一帧余量
        int maxDelay = CALIBRATE_MAX_DELAY_MS * sampleRate / 1000;
        this.historySamples = maxDelay + this.taps + sampleRate / 50 + 64;
        this.reference = new short[historySamples];
        this.weights = new float[this.taps];
        this.tapInput = new float[this.taps];
    }

    /**
     * 送入一帧下行参考音频（8kHz 16bit 单声道 PCM，即真正发给 Asterisk 的那一路）
     */
    public synchronized void feedReference(byte[] pcm) {
        if (pcm == null || pcm.length == 0) {
            return;
        }
        for (int i = 0; i + 1 < pcm.length; i += 2) {
            reference[(int) (fedSamples % historySamples)] = (short) ((pcm[i] & 0xFF) | (pcm[i + 1] << 8));
            fedSamples++;
        }
    }

    /**
     * 对消一帧上行音频，返回可直接送模型/留档的 8kHz PCM
     */
    public synchronized byte[] process(byte[] mic) {
        if (mic == null || mic.length == 0) {
            return mic;
        }
        processedFrames++;
        boolean calibrate = processedFrames % CALIBRATE_WINDOW_FRAMES == 0 && fedSamples > historySamples;
        if (calibrate) {
            tryCalibrate(mic);
        }

        int sampleCount = mic.length / 2;
        byte[] out = new byte[sampleCount * 2];
        for (int i = 0; i < sampleCount; i++) {
            long newest = fedSamples - 1;
            // 参考信号不足时（刚开始播放）直接透传，避免用零参考学出错误系数
            boolean ready = newest >= sampleCount + delaySamples + taps;
            float estimate = 0f;
            if (ready) {
                for (int t = 0; t < taps; t++) {
                    // 参考流与上行帧对齐：最新参考样本对应当前帧最后一个样本，向前回溯时延与抽头
                    long idx = newest - (sampleCount - 1) + i - delaySamples - t;
                    // 环形索引统一取正模
                    int pos = (int) ((idx % historySamples + historySamples) % historySamples);
                    float x = reference[pos] / 32768f;
                    tapInput[t] = x;
                    estimate += weights[t] * x;
                }
            }
            float d = ((mic[i * 2] & 0xFF) | (mic[i * 2 + 1] << 8)) / 32768f;
            float e = d - estimate;

            double refEnergy = energyOfTapInput();
            boolean doubleTalk = refEnergy * DOUBLE_TALK_RATIO < d * d && refEnergy > ACTIVE_REF_ENERGY;
            if (ready && !doubleTalk && refEnergy > 0d) {
                float norm = (float) (refEnergy) + 1e-9f;
                float mu = step / norm;
                for (int t = 0; t < taps; t++) {
                    weights[t] += mu * e * tapInput[t];
                    // 发散保护：单个系数越界即清零重来（说明参考/上行链路异常）
                    if (Float.isNaN(weights[t]) || weights[t] > 1e3f || weights[t] < -1e3f) {
                        weights[t] = 0f;
                    }
                }
            }
            int v = Math.round(e * 32768f);
            if (v > Short.MAX_VALUE) {
                v = Short.MAX_VALUE;
            } else if (v < Short.MIN_VALUE) {
                v = Short.MIN_VALUE;
            }
            out[i * 2] = (byte) (v & 0xFF);
            out[i * 2 + 1] = (byte) ((v >> 8) & 0xFF);
        }
        return out;
    }

    /** 参考向量能量（用于归一化与双讲判定） */
    private double energyOfTapInput() {
        double sum = 0d;
        for (float x : tapInput) {
            sum += (double) x * x;
        }
        return sum;
    }

    /**
     * 自动时延校准：仅在“单讲”（下行有能量、上行接近静音）时执行，
     * 用归一化互相关在搜索范围内找最佳回波时延，连续多帧一致才切换。
     */
    private void tryCalibrate(byte[] mic) {
        int sampleCount = mic.length / 2;
        double micEnergy = 0d;
        for (int i = 0; i < sampleCount; i++) {
            float m = ((mic[i * 2] & 0xFF) | (mic[i * 2 + 1] << 8)) / 32768f;
            micEnergy += (double) m * m;
        }
        micEnergy /= Math.max(1, sampleCount);

        // 参考能量取当前抽头窗
        double refEnergy = 0d;
        for (int t = 0; t < taps; t++) {
            long idx = fedSamples - 1 - delaySamples - t;
            int pos = (int) ((idx % historySamples + historySamples) % historySamples);
            float x = reference[pos] / 32768f;
            refEnergy += (double) x * x;
        }
        refEnergy /= taps;
        if (refEnergy < SINGLE_TALK_REF_ENERGY / 32768d / 32768d || micEnergy > refEnergy * SINGLE_TALK_RATIO) {
            return;
        }

        long newest = fedSamples - 1;
        double bestScore = -1d;
        int bestDelay = delaySamples;
        for (int delayMs = CALIBRATE_MIN_DELAY_MS; delayMs <= CALIBRATE_MAX_DELAY_MS; delayMs += CALIBRATE_STEP_MS) {
            int delay = delayMs * sampleRate / 1000;
            if (newest - delay - sampleCount - taps < 0) {
                continue;
            }
            double dot = 0d;
            double refSq = 0d;
            for (int i = 0; i < sampleCount; i++) {
                long idx = newest - (sampleCount - 1) + i - delay;
                int pos = (int) ((idx % historySamples + historySamples) % historySamples);
                float r = reference[pos] / 32768f;
                float m = ((mic[i * 2] & 0xFF) | (mic[i * 2 + 1] << 8)) / 32768f;
                dot += (double) r * m;
                refSq += (double) r * r;
            }
            double score = refSq > 1e-12d ? dot / Math.sqrt(refSq * micEnergy * sampleCount) : 0d;
            if (score > bestScore) {
                bestScore = score;
                bestDelay = delay;
            }
        }

        lastCorrScore = bestScore;
        if (bestScore < CALIBRATE_CORR_THRESHOLD || bestDelay == delaySamples) {
            return;
        }
        if (pendingDelay == bestDelay) {
            pendingConfirm++;
        } else {
            pendingDelay = bestDelay;
            pendingConfirm = 1;
        }
        if (pendingConfirm >= CALIBRATE_CONFIRM_FRAMES) {
            log.info("[AEC] 自动校准回波时延: {}ms -> {}ms, 互相关得分={}, 已处理帧={}",
                    delaySamples * 1000 / sampleRate, bestDelay * 1000 / sampleRate,
                    String.format("%.3f", bestScore), processedFrames);
            delaySamples = bestDelay;
            java.util.Arrays.fill(weights, 0f);
            pendingDelay = -1;
            pendingConfirm = 0;
        }
    }

    /** 待确认的候选时延（样本），-1 表示无 */
    private int pendingDelay = -1;
    /** 候选时延连续命中次数 */
    private int pendingConfirm = 0;
}
