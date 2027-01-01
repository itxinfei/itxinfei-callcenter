package com.itxinfei.callcenter.aster.tripartite;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonValue;
import com.itxinfei.callcenter.aster.tripartite.ali.AliAsrClient;
import com.itxinfei.callcenter.aster.tripartite.ali.AliTtsClient;
import com.itxinfei.callcenter.aster.tripartite.dashscope.DashScopeAsrClient;
import com.itxinfei.callcenter.aster.tripartite.dashscope.DashScopeTtsClient;
import com.itxinfei.callcenter.aster.tripartite.dianxin.DianxinAsrClient;
import com.itxinfei.callcenter.aster.tripartite.dianxin.DianxinTtsClient;
import com.itxinfei.callcenter.common.enums.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import com.itxinfei.callcenter.aster.internal.audio.AsrClient;
import com.itxinfei.callcenter.aster.internal.audio.TtsClient;

/**
 * 语音模型 enum
 *
 * @author itxinfei（心飞为你飞）
 */
@Getter
@AllArgsConstructor
@JsonFormat(shape = JsonFormat.Shape.OBJECT)
public enum VoiceModelEnum implements ArrayValuable<VoiceModelEnum> {


    ALI("ali", "阿里云服务", AliAsrClient.class, AliTtsClient.class),
    DIANXIN("dianxin", "电信服务", DianxinAsrClient.class, DianxinTtsClient.class),
    DASHSCOPE("dashscope", "通义千问", DashScopeAsrClient.class, DashScopeTtsClient.class);

    @JsonValue
    private String code;
    private String desc;
    private Class<? extends AsrClient> asrClientClass;
    private Class<? extends TtsClient> ttsClientClass;

    /**
     * @return 数组
     */
    @Override
    public VoiceModelEnum[] array() {
        return values();
    }
}
