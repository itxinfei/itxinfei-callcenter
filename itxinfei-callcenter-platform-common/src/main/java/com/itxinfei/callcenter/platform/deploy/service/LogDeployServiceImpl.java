package com.itxinfei.callcenter.platform.deploy.service;

import com.itxinfei.callcenter.platform.deploy.DeployService;
import com.itxinfei.callcenter.platform.util.ChainMap;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.util.Map;

/**
 * 日志部署扩展：指定 logback 配置并提高 trace 过滤器顺序。
 *
 * @author itxinfei（心飞为你飞）
 */
public class LogDeployServiceImpl implements DeployService {

    @Override
    public void deploy(SpringApplication builder, ConfigurableEnvironment properties, String appName, String profile) {
        Map<String, Object> map = ChainMap.<String, Object>create()
                .put("logging.config", "classpath:itxinfei-callcenter-log/itxinfei-callcenter-logback-spring.xml")
                .put("spring.sleuth.web.filterOrder", Integer.MIN_VALUE)
                .map();
        properties.getPropertySources().addFirst(new MapPropertySource("logDeployService", map));
    }

    @Override
    public int getOrder() {
        return Integer.MIN_VALUE;
    }
}
