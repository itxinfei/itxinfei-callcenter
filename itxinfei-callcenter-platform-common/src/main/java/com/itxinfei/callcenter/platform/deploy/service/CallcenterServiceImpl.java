package com.itxinfei.callcenter.platform.deploy.service;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.lang.Editor;
import com.itxinfei.callcenter.platform.deploy.DeployService;
import com.itxinfei.callcenter.platform.deploy.property.CallcenterProperties;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.ChainMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.util.StringUtils;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Map;

/**
 * 把部署属性（itxinfei-callcenter.*）与 spring.application.name / spring.profiles.active 注入最高优先级属性源。
 *
 * @author itxinfei（心飞为你飞）
 */
public class CallcenterServiceImpl implements DeployService {

    private static final Logger log = LoggerFactory.getLogger(CallcenterServiceImpl.class);

    private static final String VERSION = "1.0.9";

    @Override
    public void deploy(SpringApplication builder, ConfigurableEnvironment environment, String appName, String profile) {
        CallcenterProperties properties = new CallcenterProperties();
        properties.setApplicationName(appName);
        try {
            InetAddress localHost = InetAddress.getLocalHost();
            properties.setHostName(Fc.toStr(localHost.getHostName(), "127.0.0.1"));
            properties.setIp(Fc.toStr(localHost.getHostAddress(), "127.0.0.1"));
        } catch (UnknownHostException e) {
            log.warn("无法获取本机信息", e);
        }
        properties.setEnv(profile);
        properties.setVersion(VERSION);
        properties.setIsLocal(isLocalDev());
        properties.setMainPackages(builder.getMainApplicationClass() == null ? null : builder.getMainApplicationClass().getPackageName());
        properties.setPort(environment.getProperty("server.port", Integer.class));

        Editor<String> keyEditor = key -> "itxinfei-callcenter." + key;
        Map<String, Object> map = BeanUtil.beanToMap(properties, ChainMap.<String, Object>create().map(), true, keyEditor);
        map.put("spring.application.name", appName);
        map.put("spring.profiles.active", profile);
        environment.getPropertySources().addFirst(new MapPropertySource("callcenterService", map));
    }

    /**
     * 非 Linux 视为本地开发环境
     */
    public static boolean isLocalDev() {
        String osName = System.getProperty("os.name");
        return StringUtils.hasText(osName) && !"LINUX".equalsIgnoreCase(osName);
    }

    @Override
    public int getOrder() {
        return Integer.MIN_VALUE;
    }
}
