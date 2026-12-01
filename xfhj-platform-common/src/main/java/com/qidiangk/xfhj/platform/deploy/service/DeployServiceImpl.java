package com.qidiangk.xfhj.platform.deploy.service;

import com.qidiangk.xfhj.platform.deploy.DeployService;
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
 * 加载 classpath 下的 xfhj-deploy.yml（可选），追加到环境末尾。
 * 项目未放置该文件时静默跳过。
 *
 * @author mr.g
 */
public class DeployServiceImpl implements DeployService {

    private static final Logger log = LoggerFactory.getLogger(DeployServiceImpl.class);

    private static final String DEPLOY_YAML = "xfhj-deploy.yml";

    @Override
    public void deploy(SpringApplication builder, ConfigurableEnvironment properties, String appName, String profile) {
        try {
            ClassPathResource resource = new ClassPathResource(DEPLOY_YAML);
            List<PropertySource<?>> sources = new YamlPropertySourceLoader().load(resource.getFilename(), resource);
            if (!sources.isEmpty()) {
                sources.forEach(source -> properties.getPropertySources().addLast(source));
            }
        } catch (IOException e) {
            log.error("读取{}文件错误", DEPLOY_YAML, e);
        }
    }

    @Override
    public int getOrder() {
        return Integer.MIN_VALUE;
    }
}
