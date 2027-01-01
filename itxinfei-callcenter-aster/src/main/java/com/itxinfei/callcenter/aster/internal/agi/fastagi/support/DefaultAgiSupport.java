package com.itxinfei.callcenter.aster.internal.agi.fastagi.support;

import lombok.extern.slf4j.Slf4j;
import org.asteriskjava.fastagi.AgiChannel;
import org.asteriskjava.fastagi.AgiRequest;
import com.itxinfei.callcenter.aster.internal.audio.AsrClient;
import com.itxinfei.callcenter.aster.internal.audio.TtsClient;
import com.itxinfei.callcenter.platform.util.SpringUtil;

/**
 * 默认实现类
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
public class DefaultAgiSupport extends AgiSupport {

    public DefaultAgiSupport(AgiChannel channel, AgiRequest request, Thread thread) {
        super(channel, request, thread);
    }

    @Override
    public void realtimeData(Boolean isBot, byte[] pcm, String content) { }

    /**
     * 初始化asr
     *
     * @return asrClient
     */
    @Override
    protected AsrClient initAsr() {
        if (SpringUtil.isExistBean(AsrClient.class)) {
            return SpringUtil.getBean(AsrClient.class);
        }
        throw new RuntimeException("没有找到AsrClient Bean, 请实现com.itxinfei.callcenter.aster.internal.audio.AsrClient接口");
    }

    /**
     * 初始化tts
     *
     * @return ttsClient
     */
    @Override
    protected TtsClient initTts() {
        if (SpringUtil.isExistBean(TtsClient.class)) {
            return SpringUtil.getBean(TtsClient.class);
        }
        throw new RuntimeException("没有找到TtsClient Bean, 请实现com.itxinfei.callcenter.aster.internal.audio.TtsClient接口");
    }
}
