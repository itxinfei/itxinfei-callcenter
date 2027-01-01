package com.itxinfei.callcenter.aster.realtime.media;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 音频采集开关初始化器
 * <br/>
 * 把 {@code asterisk.media.capture.enabled} 写入 {@link RealtimeMediaPipeline} 的全局开关。
 * 默认开启，保证质检、WAV 对账等既有行为不变；容量压测时置 false，
 * 跳过留档缓冲累积与 WAV 拼装，避免把压测数据算进内存账单。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
public class MediaCaptureSwitch implements InitializingBean {

    @Value("${asterisk.media.capture.enabled:true}")
    private boolean enabled;

    @Override
    public void afterPropertiesSet() {
        RealtimeMediaPipeline.setCaptureEnabled(enabled);
        log.info("[RealtimeMedia] 音频采集开关已初始化, capture.enabled={}", enabled);
    }
}
