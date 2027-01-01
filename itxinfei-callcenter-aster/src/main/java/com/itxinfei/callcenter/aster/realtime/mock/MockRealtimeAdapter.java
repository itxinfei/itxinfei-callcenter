package com.itxinfei.callcenter.aster.realtime.mock;

import com.itxinfei.callcenter.aster.realtime.model.RealtimeModelAdapter;
import com.itxinfei.callcenter.aster.realtime.model.RealtimeModelSession;
import com.itxinfei.callcenter.aster.realtime.model.RealtimeSessionConfig;
import com.itxinfei.callcenter.aster.realtime.model.RealtimeSessionListener;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 压测用实时模型替身适配策略
 * <br/>
 * 用途：在没有真实模型（无 API KEY / 无 GPU）或不想消耗额度时，把 AudioSocket 全链路跑起来，
 * 用真实的下行音频流把 AudioPacer、缓冲与线程模型压出来。只测媒体链路，不测语义。
 * <p>
 * 开关：{@code asterisk.realtime.mock=true}（默认关）。关闭时本 Bean 不注册，
 * 与生产的真实厂商适配器完全隔离。
 * <p>
 * 厂商标识故意与 {@link com.itxinfei.callcenter.aster.tripartite.dashscope.realtime.VllmOmniAdapter}
 * 同名，配合 {@code @Order(0)} 优先命中，压测时无需改动数据库里的智能体配置。
 * <br/>
 * <b>禁止在生产环境开启</b>：它只回固定单音，不具备任何对话能力。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@Order(0)
@ConditionalOnProperty(name = "asterisk.realtime.mock", havingValue = "true")
public class MockRealtimeAdapter implements RealtimeModelAdapter {

    /** 与真实厂商同名，压测不改库即可接管 */
    public static final String PROVIDER = "dashscope";

    /** 输入采样率（Hz），与 VllmOmni 保持一致，让上游重采样逻辑照常执行 */
    public static final int INPUT_RATE = 16000;

    /** 输出采样率（Hz） */
    public static final int OUTPUT_RATE = 24000;

    public MockRealtimeAdapter() {
        log.warn("[Realtime] 压测替身适配器已启用（asterisk.realtime.mock=true），仅用于媒体链路压测，不产生真实对话");
    }

    @Override
    public String provider() {
        return PROVIDER;
    }

    @Override
    public boolean supports(RealtimeSessionConfig config) {
        return config != null;
    }

    @Override
    public Integer getOutputSampleRate(RealtimeSessionConfig config) {
        return OUTPUT_RATE;
    }

    @Override
    public Integer getInputSampleRate(RealtimeSessionConfig config) {
        return INPUT_RATE;
    }

    @Override
    public RealtimeModelSession createSession(RealtimeSessionConfig config, RealtimeSessionListener listener) {
        return new MockRealtimeSession(config, listener, OUTPUT_RATE);
    }
}
