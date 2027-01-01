package com.itxinfei.callcenter.aster.realtime.seat;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 坐席实时助手事件：AI 会话中推给坐席单屏的增量信息。
 * <br/>
 * 通过 Redis {@code itxinfei-callcenter:seat-assistant} 主题广播，承载该通道的实例把事件投递给本机订阅的 SSE 连接，
 * 因此坐席无论从哪个实例进入都能收到自己通话的实时转写与预警。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Accessors(chain = true)
public class SeatAssistantEvent {

    /** 事件类型 */
    public enum Type {
        /** 客户本句话转写 */
        USER_TEXT,
        /** 模型本轮应答文本 */
        BOT_TEXT,
        /** 本轮结束（含是否被打断） */
        TURN_DONE,
        /** 预警：抢话/静默等 */
        ALERT
    }

    /** 预警类型 */
    public enum AlertType {
        /** 客户抢话，打断了 AI 播报 */
        BARGE_IN,
        /** 客户持续静默 */
        SILENCE,
        /** 客户长时间静默，即将结束通话 */
        SILENCE_HANGUP,
        /** 客户这句带明显负面情绪（规则粗判，命中词见消息） */
        EMOTION_NEGATIVE
    }

    private Type type;
    /** 通话 UniqueID，对应 call_info.linked_id，坐席端按此订阅 */
    private String linkedId;
    /** Asterisk 通道名，日志定位用 */
    private String channel;
    /** 轮次序号 */
    private long seq;
    /** 转写文本（USER_TEXT/BOT_TEXT） */
    private String text;
    /** TURN_DONE：本轮是否被客户打断 */
    private boolean interrupted;
    /** ALERT：预警类型 */
    private AlertType alertType;
    /** ALERT：可读提示 */
    private String message;
    /** 事件时间戳（毫秒） */
    private long timestamp = System.currentTimeMillis();
}
