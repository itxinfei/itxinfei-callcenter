package com.itxinfei.callcenter.log.properties;

import com.alibaba.fastjson2.JSON;
import jakarta.annotation.PostConstruct;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;
import org.springframework.validation.annotation.Validated;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 接口监控配置
 *
 * @ClassName MonitorRestfulProperties
 * @Author 心飞为你飞
 */
@Slf4j
@Data
@ConfigurationProperties(prefix = "itxinfei-callcenter.monitor-restful")
@Validated
public class MonitorRestfulProperties {

    /**
     * 是否启用接口监控
     */
    private Boolean enable = false;
    /**
     * 监控时间，cron表达式
     */
    private String cron = "0 0 1 * * ?";
    /**
     * 监控项目列表
     */
    private List<Route> routes = new ArrayList<>();

    /**
     * 所有服务得鉴权信息
     */
    @NestedConfigurationProperty
    private AuthInfoConfiguration auth = null;

    @Data
    public static class Route{
        /**
         * 项目名称
         */
        private String name;
        /**
         * 获取接口信息地址
         */
        private String url = "/v3/api-docs";
        /**
         * 项目地址
         */
        @NotBlank
        private String location;

        /**
         * 鉴权信息
         */
        @NestedConfigurationProperty
        private AuthInfoConfiguration auth = null;
    }

    @PostConstruct
    private void validatedRoutesName(){
        List<String> routeNames = routes.stream().map(Route::getName).distinct().collect(Collectors.toList());
        log.info("监控项目列表：{}",JSON.toJSONString(routeNames));
        if (routeNames.size() != routes.size()){
            throw new IllegalStateException("监控项目名称重复，请检查itxinfei-callcenter.monitor-restful.routes.name配置");
        }
        // 开启监控却没配任何项目：服务列表/接口树会一直是空的，页面看不出是「没配」还是「坏了」，这里直接点出来（O-T8-01）
        if (Boolean.TRUE.equals(enable) && routes.isEmpty()){
            log.warn("接口监控已开启（itxinfei-callcenter.monitor-restful.enable=true）但 routes 为空，"
                    + "监控设置页的服务列表与接口树会没有数据；请配置 itxinfei-callcenter.monitor-restful.routes");
        }
    }
}
