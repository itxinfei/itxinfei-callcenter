package com.itxinfei.callcenter.aster.internal.ami;

import cn.hutool.core.annotation.AnnotationUtil;
import cn.hutool.core.exceptions.ExceptionUtil;
import cn.hutool.core.util.ClassUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.asteriskjava.live.AsteriskServer;
import org.asteriskjava.live.DefaultAsteriskServer;
import org.asteriskjava.manager.DefaultManagerConnection;
import org.asteriskjava.manager.ManagerConnection;
import org.asteriskjava.manager.ManagerEventListener;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import com.itxinfei.callcenter.aster.internal.ami.annotation.AmiListener;
import com.itxinfei.callcenter.aster.internal.properties.AsteriskAmiProperties;
import com.itxinfei.callcenter.aster.listener.AmdEvent;
import com.itxinfei.callcenter.aster.listener.AmdResultListener;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@AutoConfiguration
@RequiredArgsConstructor
@EnableConfigurationProperties(AsteriskAmiProperties.class)
@ConditionalOnMissingBean(ManagerConnection.class)
@Slf4j
public class AmiConfig {

    /**
     * AMI 事件分发线程：单线程、守护、无界队列。
     *
     * <p>为什么必须把监听回调从 asterisk-java 的事件泵上摘下来：asterisk-java 的 AsyncEventPump
     * 是单线程同步遍历所有 {@code ManagerEventListener}，任一 handler 里的 DB/远程调用都会把整条泵堵住；
     * 泵堵了以后同一条连接上的 {@code sendAction}（如 {@code core show channels concise}）响应排队超时，
     * 状态扫描拿不到快照又静默跳过，最终坐席永久卡在"通话中"（CC-P2-03 / CC-P2-02）。</p>
     *
     * <p>单线程保证事件按到达顺序处理，不会把状态机事件（Bridge → Hangup）乱序；
     * 队列无界 + 单线程，慢 handler 只是让事件延后，不再拖累 AMI 命令通道。</p>
     */
    @Bean(destroyMethod = "shutdown")
    public ExecutorService amiEventDispatcher() {
        return Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "ami-event-dispatch");
            thread.setDaemon(true);
            return thread;
        });
    }

    @Bean
    public ManagerConnection managerConnection(AsteriskAmiProperties amiProperties, List<ManagerEventListener> listenerList,
                                                ExecutorService amiEventDispatcher) {

        ManagerConnection managerConnection = new DefaultManagerConnection(amiProperties.getHost(), amiProperties.getPort(), amiProperties.getUsername(), amiProperties.getPassword());

        if (Fc.isNotEmpty(listenerList)){
            managerConnection.addEventListener(event -> {
                // 只负责投递，不在这里执行业务：执行慢也不会堵住 AMI 事件泵和 sendAction
                amiEventDispatcher.execute(() -> dispatchToListeners(event, listenerList));
            });
        }

        try {
            managerConnection.login();
        } catch (Exception e){
            log.error("AMI 登录异常===>>{}:{} user={} \n {}", amiProperties.getHost(), amiProperties.getPort(), amiProperties.getUsername(), ExceptionUtil.stacktraceToString(e));
        }

        // AMD 结果回传（D-T56-04）：dialplan 宏用 UserEvent 抛回 linked_id/状态，
        // 不注册具体子类时 asterisk-java 只会给出丢光自定义头的 ManagerEvent，监听器收不到
        managerConnection.registerUserEventClass(AmdEvent.class);

        return managerConnection;
    }

    /** 事件 → 全部匹配的监听器；单个监听器异常不影响其它监听器与后续事件 */
    private void dispatchToListeners(org.asteriskjava.manager.event.ManagerEvent event, List<ManagerEventListener> listenerList) {
        listenerList.forEach(managerEventListener -> {
            AmiListener amiListener = AnnotationUtil.getAnnotation(managerEventListener.getClass(), AmiListener.class);
            try {
                if (Fc.isNull(amiListener) || Fc.isEmpty(amiListener.value())){
                    managerEventListener.onManagerEvent(event);
                } else {
                    if (Arrays.stream(amiListener.value()).anyMatch(clz-> ClassUtil.isAssignable(clz, event.getClass()))){
                        managerEventListener.onManagerEvent(event);
                    }
                }
            } catch (Exception e) {
                log.error("Asterisk监听事件异常===>>", e);
            }
        });
    }

    @Bean(destroyMethod = "shutdown")
    @ConditionalOnBean(ManagerConnection.class)
    public AsteriskServer asteriskServer(ManagerConnection managerConnection) {
        return new DefaultAsteriskServer(managerConnection);
    }

}

