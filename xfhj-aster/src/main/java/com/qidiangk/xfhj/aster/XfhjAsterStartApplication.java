package com.qidiangk.xfhj.aster;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.cloud.openfeign.EnableFeignClients;
import com.qidiangk.xfhj.common.constants.AppConstant;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import com.qidiangk.xfhj.platform.deploy.XfhjApplication;

/**
 * 呼叫中心管理入口
 *
 * @author mr.g
 */
@SpringBootConfiguration
@EnableAutoConfiguration
@ComponentScan(
        basePackages = "com.qidiangk.xfhj.aster",
        // Boot 4 移除了 @SpringBootApplication 默认的 AutoConfigurationExcludeFilter：
        // 标注 @AutoConfiguration 的类会被组件扫描再次捕获。aster 的 ai.config 下两个配置类
        // 已由 META-INF/...AutoConfiguration.imports 与 AiAutoConfigGuard 管理（按 API key 启停），
        // 不能再被扫描重复加载，故在此显式排除。
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = {com.qidiangk.xfhj.aster.ai.config.ChatClientAutoConfiguration.class,
                        com.qidiangk.xfhj.aster.ai.config.PromptAutoConfiguration.class}))
@EnableFeignClients(basePackages = {"com.qidiangk.xfhj.*.api"})
@EnableAsync
@EnableScheduling
public class XfhjAsterStartApplication {

    public static void main(String[] args) {
        XfhjApplication.run(AppConstant.JPOWER_SMART_ASTER, XfhjAsterStartApplication.class,args);
    }

}
