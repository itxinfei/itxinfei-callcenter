package com.itxinfei.callcenter.platform.deploy.service;

import com.itxinfei.callcenter.platform.deploy.DeployService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.util.List;

/**
 * 加载 classpath 下的 itxinfei-callcenter-deploy.yml（可选），追加到环境末尾。
 * 项目未放置该文件时静默跳过。
 *
 * @author itxinfei（心飞为你飞）
 */
public class DeployServiceImpl implements DeployService {

    private static final Logger log = LoggerFactory.getLogger(DeployServiceImpl.class);

    private static final String DEPLOY_YAML = "itxinfei-callcenter-deploy.yml";

    @Override
    public void deploy(SpringApplication builder, ConfigurableEnvironment properties, String appName, String profile) {
        ClassPathResource resource = new ClassPathResource(DEPLOY_YAML);
        // 必须先判存在：Spring 7 的 YamlPropertySourceLoader 对缺失资源抛的是 IllegalStateException，
        // 不是 IOException，只 catch IOException 会让缺文件直接拖垮启动（与"可选配置"的约定相反）
        if (!resource.exists()) {
            log.debug("{} 不存在，跳过", DEPLOY_YAML);
            return;
        }
        try {
            List<PropertySource<?>> sources = new YamlPropertySourceLoader().load(resource.getFilename(), resource);
            if (!sources.isEmpty()) {
                sources.forEach(source -> properties.getPropertySources().addLast(source));
            }
        } catch (IOException | IllegalStateException e) {
            log.error("读取{}文件错误", DEPLOY_YAML, e);
        }
    }

    @Override
    public int getOrder() {
        return Integer.MIN_VALUE;
    }
}
