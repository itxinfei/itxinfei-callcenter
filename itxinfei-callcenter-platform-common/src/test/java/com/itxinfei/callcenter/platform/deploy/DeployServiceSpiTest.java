package com.itxinfei.callcenter.platform.deploy;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.ServiceLoader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * DeployService SPI 装载回归：文件名与实现类名必须一致，否则 ServiceLoader 静默加载 0 个实现，
 * 部署属性（itxinfei-callcenter-deploy.yml、itxinfei-callcenter.*、logback 配置）全部失效且不报错，是最隐蔽的失效方式。
 *
 * <p>历史事故：去 jpower 化时接口已改 com.itxinfei.*，但 META-INF/services 文件名与内容仍是
 * com.qidiangk.*，导致五个入口（boot/aster/auth/gateway/maxkb）的扩展都没生效。</p>
 */
class DeployServiceSpiTest {

    @Test
    void serviceLoaderLoadsAllThreeImplementations() {
        List<DeployService> services = ServiceLoader.load(DeployService.class).stream()
                .map(ServiceLoader.Provider::get)
                .toList();

        assertEquals(3, services.size(), "DeployService SPI 应装载 3 个实现，实际: " + services);
        assertTrue(services.stream().anyMatch(s -> s instanceof com.itxinfei.callcenter.platform.deploy.service.DeployServiceImpl),
                "缺少 DeployServiceImpl（itxinfei-callcenter-deploy.yml）");
        assertTrue(services.stream().anyMatch(s -> s instanceof com.itxinfei.callcenter.platform.deploy.service.CallcenterServiceImpl),
                "缺少 CallcenterServiceImpl（itxinfei-callcenter.* 部署属性）");
        assertTrue(services.stream().anyMatch(s -> s instanceof com.itxinfei.callcenter.platform.deploy.service.LogDeployServiceImpl),
                "缺少 LogDeployServiceImpl（logback 配置）");
    }
}
