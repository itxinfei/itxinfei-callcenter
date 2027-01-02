package com.itxinfei.callcenter.aster.internal.agi.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.asteriskjava.fastagi.AgiScript;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.SmartLifecycle;
import org.springframework.context.annotation.Bean;
import com.itxinfei.callcenter.aster.internal.agi.AGIServer;
import com.itxinfei.callcenter.aster.internal.agi.fastagi.support.AgiHangupEventManager;
import com.itxinfei.callcenter.aster.internal.properties.AsteriskAgiProperties;

import java.util.List;

@AutoConfiguration
@RequiredArgsConstructor
@EnableConfigurationProperties(AsteriskAgiProperties.class)
@ConditionalOnMissingBean(AGIServer.class)
@Slf4j
public class AgiConfig implements SmartLifecycle{

    private AGIServer agiServer;
    private boolean running = false;

    private final List<? extends AgiScript> scriptList;
    private final AsteriskAgiProperties asteriskProperties;

    @Bean
    @ConditionalOnMissingBean
    public AgiHangupEventManager agiHangupEventManager(){
        return new AgiHangupEventManager();
    }

    @Override
    public void start() {
        agiServer = new  AGIServer(scriptList, asteriskProperties);
        // 启动
        agiServer.start();
        running = true;
    }

    @Override
    public void stop() {
        if (agiServer != null) {
            agiServer.shutdown();
        }
        running = false;
    }

    /**
     * AGI 服务是否在监听（已绑定端口并进入 accept 循环）。
     * <p>给告警采样等场景做「AGI 可用性」判据；不要改用新建 TCP 连接探活，
     * 那会被 asterisk-java 记成 {@code No script configured} ERROR 噪音。</p>
     */
    public boolean isAgiListening() {
        return agiServer != null && agiServer.isListening();
    }

    @Override
    public boolean isRunning() {
        return running;
    }

}

