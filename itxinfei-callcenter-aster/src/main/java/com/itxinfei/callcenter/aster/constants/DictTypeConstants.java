package com.itxinfei.callcenter.aster.constants;

/**
 * @author itxinfei（心飞为你飞）
 */
public interface DictTypeConstants {

    /**
     * 流程类型 （1：呼入 2：呼出）
     **/
    String CALL_ROUTE_PROCESS = "CALL_ROUTE_PROCESS";
    /**
     * 配置类型
     **/
    String CALL_ROUTE_TYPE = "CALL_ROUTE_TYPE";
    /**
     * 播放状态 （1:已播放 0:未播放 2:播放中）
     **/
    String OUT_CALLS_STATUS = "OUT_CALLS_STATUS";
    String CALL_STATE = "CALL_STATE";
    /**
     * 模型厂商
     **/
    String MODEL_PROVIDER = "MODEL_PROVIDER";
    /**
     * 模型类型
     **/
    String MODEL_TYPE = "MODEL_TYPE";
    /**
     * 模型接入协议：openai-realtime / openai-chat / volc-realtime / iflytek-ws / cascaded
     **/
    String MODEL_PROTOCOL = "MODEL_PROTOCOL";
    /**
     * 请求方式
     **/
    String REQUEST_METHODE = "REQUEST_METHODE";
    /**
     * 音色创建类型
     **/
    String VOICE_CREATE_TYPE = "VOICE_CREATE_TYPE";

}
