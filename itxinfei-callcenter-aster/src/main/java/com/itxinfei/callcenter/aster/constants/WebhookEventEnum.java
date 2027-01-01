package com.itxinfei.callcenter.aster.constants;

import java.util.Arrays;

/**
 * 可订阅的呼叫事件类型。
 *
 * <p>事件名同时是对外契约的一部分，改动需要同步通知已接入的业务系统，不要随意重命名。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
public enum WebhookEventEnum {

    /** 通话接通并落库（含外呼） */
    CALL_BEGIN("call.begin", "通话开始"),

    /** 通话挂断，携带挂断状态与挂断方 */
    CALL_HANGUP("call.hangup", "通话结束"),

    /** AI 摘要生成完成（挂机后异步生成，失败不发布） */
    CALL_SUMMARY_READY("call.summary.ready", "摘要生成"),

    /** 录音转写完成（ASR 成功落库后发布） */
    CALL_TRANSCRIPT_READY("call.transcript.ready", "转写完成"),

    /** 来电进入技能组队列 */
    QUEUE_JOIN("queue.join", "进入队列"),

    /** 来电离开队列（被接听或超时） */
    QUEUE_LEAVE("queue.leave", "离开队列"),

    /** 来电在队列中放弃 */
    QUEUE_ABANDON("queue.abandon", "队列放弃");

    private final String code;
    private final String description;

    WebhookEventEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    /**
     * 事件编码是否合法；用于保存订阅时校验 events 配置
     */
    public static boolean isValid(String code) {
        if (code == null || code.isBlank()) {
            return false;
        }
        return Arrays.stream(values()).anyMatch(item -> item.code.equals(code.trim()));
    }

    /**
     * 解析逗号分隔的事件编码，过滤掉非法值；全部非法时返回空数组（表示不限事件）
     */
    public static String[] parse(String events) {
        if (events == null || events.isBlank()) {
            return new String[0];
        }
        return Arrays.stream(events.split(","))
                .map(String::trim)
                .filter(WebhookEventEnum::isValid)
                .toArray(String[]::new);
    }
}
