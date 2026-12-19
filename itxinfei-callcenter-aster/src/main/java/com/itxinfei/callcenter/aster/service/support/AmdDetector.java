package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.platform.util.Fc;

/**
 * Asterisk AMD（自动机器检测）结果识别。
 *
 * <p>留言信箱、传真机接起电话时，CDR 看起来是「已接通」，但实际没跟真人说上话：
 * AI 白聊一通、质检拿不到有效对话、外呼统计的接通率还虚高。这里只做归一化与判定，
 * 真正的音频检测由 Asterisk 的 {@code AMD()} 应用完成（见 OutAgiHandler）。</p>
 *
 * @author itxinfei
 */
public final class AmdDetector {

    /** 真人 */
    public static final String HUMAN = "HUMAN";
    /** 机器（含语音信箱、彩铃机器人等） */
    public static final String MACHINE = "MACHINE";
    /** 传真 */
    public static final String FAX = "FAX";

    private AmdDetector() {
    }

    /**
     * 把通道变量里的 AMDSTATUS 归一化。
     * <p>Asterisk 官方取值是 NOTSURE / HUMAN / MACHINE / FAX / UNKNOWN；
     * 部分线路商自定义文本里带 MACHINE/FAX 字样的也一并认掉，认不出就返回原值。</p>
     *
     * @return 归一化后的状态；没有检测过则返回 null
     */
    public static String normalize(String raw) {
        if (Fc.isBlank(raw)) {
            return null;
        }
        String value = raw.trim().toUpperCase();
        if (value.contains("MACHINE")) {
            return MACHINE;
        }
        if (value.contains("FAX")) {
            return FAX;
        }
        if (value.contains("HUMAN")) {
            return HUMAN;
        }
        return value;
    }

    /** 是否算机器应答：留言信箱、传真都不是真人，重呼策略应当把它们当作未触达 */
    public static boolean isMachine(String normalized) {
        return MACHINE.equals(normalized) || FAX.equals(normalized);
    }
}
