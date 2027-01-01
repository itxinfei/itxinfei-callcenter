package com.itxinfei.callcenter.aster;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.cloud.openfeign.EnableFeignClients;
import com.itxinfei.callcenter.common.constants.AppConstant;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import com.itxinfei.callcenter.platform.deploy.CallcenterApplication;

/**
 * 呼叫中心管理入口
 *
 * @author itxinfei（心飞为你飞）
 */
@SpringBootConfiguration
@EnableAutoConfiguration
@ComponentScan(
        basePackages = "com.itxinfei.callcenter.aster",
        // Boot 4 移除了 @SpringBootApplication 默认的 AutoConfigurationExcludeFilter：
        // 标注 @AutoConfiguration 的类会被组件扫描再次捕获。aster 的 ai.config 下两个配置类
        // 已由 META-INF/...AutoConfiguration.imports 与 AiAutoConfigGuard 管理（按 API key 启停），
        // 不能再被扫描重复加载，故在此显式排除。
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = {com.itxinfei.callcenter.aster.ai.config.ChatClientAutoConfiguration.class,
                        com.itxinfei.callcenter.aster.ai.config.PromptAutoConfiguration.class}))
@EnableFeignClients(basePackages = {"com.itxinfei.callcenter.*.api"})
@EnableAsync
@EnableScheduling
public class CallcenterAsterStartApplication {

    public static void main(String[] args) {
        CallcenterApplication.run(AppConstant.ITXINFEI_CALLCENTER_SMART_ASTER, CallcenterAsterStartApplication.class,args);
    }

}
