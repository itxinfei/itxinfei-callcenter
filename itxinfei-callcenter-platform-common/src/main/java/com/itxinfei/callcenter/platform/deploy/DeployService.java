package com.itxinfei.callcenter.platform.deploy;

import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;

/**
 * 启动部署扩展点：在环境准备阶段注入属性源，按 order 顺序执行。
 * 由 CallcenterApplication 通过 ServiceLoader 发现，业务模块可用 @AutoService 注册。
 *
 * @author itxinfei（心飞为你飞）
 */
public interface DeployService extends Ordered {

    /**
     * 启动时处理 SpringApplication 环境
     *
     * @param builder   启动器
     * @param properties 环境
     * @param appName    项目名称
     * @param profile    生效环境（dev/test/prod）
     */
    void deploy(SpringApplication builder, ConfigurableEnvironment properties, String appName, String profile);

    @Override
    default int getOrder() {
        return 0;
    }
}
