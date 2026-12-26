package com.itxinfei.callcenter.aster.tripartite.property;


import com.alibaba.fastjson.PropertyNamingStrategy;
import com.alibaba.fastjson.annotation.JSONType;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.io.Serializable;
import java.util.List;

@Data
@Component
@ConfigurationProperties(prefix = "ivr.dianxin")
public class DianxinProperty {

    /**
     * appId
     */
    private String appId;
    /**
     * appKey
     */
    private String appKey;
    /**
     * 签名 region（电信要求的省份缩写，如 NM=内蒙古）；默认 NM 保持既有行为，可用 ivr.dianxin.region / IVR_DIANXIN_REGION 覆盖
     */
    private String region = "NM";
    /**
     * WebSocket 会话空闲上限秒数：超过该时长没有任何消息即由容器关闭会话，兜住服务端不回消息时客户端无限挂起。
     * <br/>
     * 取值需大于业务最长正常间隔（ASR 句尾静音、TTS 合成），默认 120s；&lt;=0 视为不限。
     */
    private Integer sessionIdleTimeoutSeconds = 120;
    /**
     * WebSocket 建连超时秒数：JSR-356 容器默认 connectTimeout=0（无限），TCP 层只能靠操作系统超时兜底；
     * 这里给 connectToServer 加一道可配上限（O-AI-01 / O-T17-02）。&lt;=0 视为不限。
     */
    private Integer connectTimeoutSeconds = 10;
    /**
     * ttsUrl
     */
    private String ttsUrl;
    /**
     * 电信TTS配置
     */
    private TtsOption ttsOption = new TtsOption();
    /**
     * asrUrl
     */
    private String asrUrl;

    /**
     * 电信ASR配置
     */
    private AsrOption asrOption = new AsrOption();

    @Data
    @JSONType(naming = PropertyNamingStrategy.SnakeCase)
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public static class TtsOption implements Serializable {
        /**
         * 音频编码格式，支持 PCM 格式，默认值：PCM
         */
        private String format;
        /**
         * 音频采样率，支持 22050Hz、16000 Hz 和 8000 Hz
         */
        private Integer sampleRate = 8000;
        /**
         * 说话人，支持音色 cixingnan、songchinan、surennan、cixingnan2、zhubonan、kefunan、zhuchinan、jilunan2、surennv、xianliaonv、 mansunv、kefunv1、huoponv、ruyanv、xinwennv、kefunv2、luolinv、huoponv2
         */
        private String voice;
        /**
         * 音量，取值范围：[0, 100]，默认值：50
         */
        private Integer volume;

        // **************** 以下不是配置项，写在这纯属是为了方便转换 ********************

        /**
         * 请求ID，记录该值便于排查问题
         */
        private String reqId;
        /**
         * 待合成的文本，需要为 UTF-8 编码
         */
        private String text;
    }

    @Data
    @JSONType(naming = PropertyNamingStrategy.SnakeCase)
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public static class AsrOption implements Serializable {
        /**
         * 音频采样率
         */
        private Integer sampleRate = 8000;
        /**
         * 	是否加标点，默认：是
         */
        private Boolean enablePunctuation;
        /**
         * 是否开启 ITN，默认：是
         */
        private Boolean enableInverseTextNormalization = false;
        /**
         * 是否开启校勘（仅对多方言服务有效），默认：否
         */
        private Boolean enableEmendation;
        /**
         * 是否开启返回词信息，默认：否
         */
        private Boolean enableWords;
        /**
         * 热词列表
         */
        private List<String> hotwords;
        /**
         * 句尾静音阈值，单位ms，最小值为10，最大无限制
         */
        private Integer maxEndSilence;
    }
}
