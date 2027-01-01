package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.platform.util.Fc;

/**
 * Asterisk AMD（自动机器检测）结果识别。
 *
 * <p>留言信箱、传真机接起电话时，CDR 看起来是「已接通」，但实际没跟真人说上话：
 * AI 白聊一通、质检拿不到有效对话、外呼统计的接通率还虚高。这里只做归一化与判定，
 * 真正的音频检测由 Asterisk 的 {@code AMD()} 应用完成（见 OutAgiHandler）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
public final class AmdDetector {

    /** 真人 */
    public static final String HUMAN = "HUMAN";
    /** 机器（含语音信箱、彩铃机器人等） */
    public static final String MACHINE = "MACHINE";
    /** 传真 */
    public static final String FAX = "FAX";

    /**
     * Dial 的 M() 宏名，对应 {@code extensions.conf} 里的 {@code [macro-itxinfei-callcenter-amd]}。
     * <p>坐席人工外呼靠它在被叫接通瞬间执行 {@code AMD()}，否则阻塞的 Dial 返回时已经检测不到问候语（D-T56-04）。</p>
     */
    public static final String AMD_MACRO = "itxinfei-callcenter-amd";

    /** AMI UserEvent 事件名：宏把 {@code linked_id/状态} 回传给业务侧落库 */
    public static final String AMD_EVENT = "itxinfei-callcenter-amd";

    /**
     * 主叫腿注入、被叫腿继承的通道变量名（值=call_info.linked_id）。
     * <p>双下划线前缀是 Asterisk 的子通道继承约定；宏内同时兼容继承后仍带前缀的版本。</p>
     */
    public static final String AMD_LINKED_VARIABLE = "__ITXINFEI_CALLCENTER_AMD_LINKED";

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
