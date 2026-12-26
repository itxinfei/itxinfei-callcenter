package com.itxinfei.callcenter.aster.internal.agi;

import cn.hutool.core.annotation.AnnotationUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.spring.SpringUtil;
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
 * @author itxinfei
 */
public class AGIServer  extends DefaultAgiServer implements Runnable {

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

    public void start(){
        new Thread(this, "AGIServer:" + this.getPort()).start();
    }

    /**
     * asterisk-java 3.42.2 的 AGI 服务端连接硬编码按 LF 切行，与 Asterisk 的 CRLF 请求头不兼容：
     * 空行被读成 {@code "\r"}，{@code FastAgiReader.readRequest()} 永不结束，Asterisk 2s 超时挂断。
     * 这里包一层去掉行尾 {@code \r}，保证 CRLF / LF 两种客户端都能正常解析。
     */
    @Override
    protected ServerSocketFacade createServerSocket() throws IOException {
        return new CrLfSafeServerSocketFacade(super.createServerSocket());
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

