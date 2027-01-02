package com.itxinfei.callcenter.aster.internal.agi;

import cn.hutool.core.annotation.AnnotationUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.spring.SpringUtil;
import lombok.extern.slf4j.Slf4j;
import org.asteriskjava.fastagi.AgiScript;
import org.asteriskjava.fastagi.DefaultAgiServer;
import org.asteriskjava.util.ServerSocketFacade;
import com.itxinfei.callcenter.aster.internal.agi.annotation.Agi;
import com.itxinfei.callcenter.aster.internal.agi.strategy.CallcenterMappingStrategy;
import com.itxinfei.callcenter.aster.internal.properties.AsteriskAgiProperties;

import java.io.IOException;
import java.util.*;

/**
 * AGI启动、路由管理
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
public class AGIServer  extends DefaultAgiServer implements Runnable {

    /** 端口被占时重试次数：15 秒一次，最长等 10 分钟 */
    private static final int BIND_RETRY_TIMES = 40;
    private static final long BIND_RETRY_INTERVAL_MS = 15_000L;
    /** 绑定成功后 accept 循环常驻，能返回只可能是被 stop；低于该时长的返回一律按绑定失败处理 */
    private static final long BIND_SUCCESS_MIN_RUN_MS = 5_000L;

    public AGIServer(List<? extends AgiScript> scriptList, AsteriskAgiProperties asteriskProperties) {
        CallcenterMappingStrategy mappingStrategy = new CallcenterMappingStrategy(loadAgiScript(scriptList));

        // 同机多实例用 port + portOffset 错开监听端口；dialplan 侧 FastAGI 地址须指向该实例实际端口
        if (asteriskProperties.getPort() != null){
            setPort(asteriskProperties.getListenPort());
        }
        if (asteriskProperties.getPoolSize() != null){
            setPoolSize(asteriskProperties.getPoolSize());
        }
        if (asteriskProperties.getMaxPoolSize() != null){
            setMaximumPoolSize(asteriskProperties.getMaxPoolSize());
        }

        this.setMappingStrategy(mappingStrategy);
    }

    /**
     * 是否已成功绑定端口并进入 accept 循环。
     * <p>供告警采样等场景判断「AGI 服务是否在监听」，替代新建空连接探活——
     * asterisk-java 会把只建连、不发完整请求头的连接记成
     * {@code No script configured for URL 'null'}（ERROR 级），自连探活会持续刷这条噪音。</p>
     */
    private volatile boolean listening = false;

    public boolean isListening() {
        return listening;
    }

    public void start(){
        new Thread(this, "AGIServer:" + this.getPort()).start();
    }

    /**
     * 启动 FastAGI 监听，端口被占用时退避重试。
     * <p>{@link DefaultAgiServer#run()} 在 bind 失败后只打一行 ERROR 就退出线程，
     * 而 HTTP、定时任务等其余功能照常，表现为「服务一切正常、所有呼叫都在 Asterisk 侧
     * 报 Couldn't connect to any host. FastAGI failed」。同机浏览器临时端口、
     * 其它项目的 dev server 都可能撞上 AGI 端口，端口释放后必须能自动恢复，不能靠重启服务。</p>
     */
    @Override
    public void run() {
        for (int attempt = 1; attempt <= BIND_RETRY_TIMES; attempt++) {
            long startedAt = System.currentTimeMillis();
            super.run();
            if (System.currentTimeMillis() - startedAt > BIND_SUCCESS_MIN_RUN_MS) {
                return;
            }
            if (attempt >= BIND_RETRY_TIMES) {
                break;
            }
            log.warn("FastAGI 端口 {} 绑定失败（可能被其它进程占用），{} 秒后重试，第 {}/{} 次",
                    getPort(), BIND_RETRY_INTERVAL_MS / 1000, attempt, BIND_RETRY_TIMES);
            try {
                Thread.sleep(BIND_RETRY_INTERVAL_MS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        log.error("FastAGI 端口 {} 连续 {} 次绑定失败，呼叫链路不可用，请检查端口占用后重启服务",
                getPort(), BIND_RETRY_TIMES);
    }

    /**
     * asterisk-java 3.42.2 的 AGI 服务端连接硬编码按 LF 切行，与 Asterisk 的 CRLF 请求头不兼容：
     * 空行被读成 {@code "\r"}，{@code FastAgiReader.readRequest()} 永不结束，Asterisk 2s 超时挂断。
     * 这里包一层去掉行尾 {@code \r}，保证 CRLF / LF 两种客户端都能正常解析。
     */
    @Override
    protected ServerSocketFacade createServerSocket() throws IOException {
        // super.createServerSocket() 正常返回即已绑定成功（绑定失败会抛 IOException），
        // 因此这里置位等价于「监听中」，可对外提供 isListening()。
        ServerSocketFacade facade = new CrLfSafeServerSocketFacade(super.createServerSocket());
        listening = true;
        return facade;
    }

    private Map<String, AgiScript> loadAgiScript(List<? extends AgiScript> scripts) {
        Map<String, AgiScript> map = new HashMap<>();
        scripts.forEach(agiScript -> {
            Agi agi = AnnotationUtil.getAnnotation(agiScript.getClass(), Agi.class);
            if (agi != null){
                map.put(agi.value(), agiScript);
            } else {
                String[] beanNames = SpringUtil.getBeanNamesForType(agiScript.getClass());
                Optional<String> optional = Arrays.stream(beanNames).filter(name-> StrUtil.equals(SpringUtil.getBean(name).getClass().getName(), agiScript.getClass().getName())).findFirst();
                optional.ifPresent(name -> map.put(name, agiScript));
            }
        });
        return map;
    }

}

