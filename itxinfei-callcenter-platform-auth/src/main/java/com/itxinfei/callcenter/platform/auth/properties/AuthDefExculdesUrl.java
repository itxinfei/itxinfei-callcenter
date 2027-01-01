package com.itxinfei.callcenter.platform.auth.properties;

import java.util.ArrayList;
import java.util.List;

/**
 * 不拦截的URL
 *
 * @author itxinfei（心飞为你飞）
 **/
public class AuthDefExculdesUrl {

    private static List<String> exculudesUrl = new ArrayList<>();

    /**
     * 口径与网关形态 {@code ExculdesUrl} 逐条一致，改动须同步那一份。
     */
    static {
        exculudesUrl.add("/auth/**");
        exculudesUrl.add("/core/system/configure");
        exculudesUrl.add("/core/tenant/configure");
        // 只放行存活探针：info 及其余端点仍需令牌（yml 仅暴露 health/info，show-details=when_authorized）
        exculudesUrl.add("/actuator/health");
        // druid 监控页与 swagger 文档不再默认匿名放行：会泄露数据库连接串、SQL 统计与全量接口清单。
        // 如需联调查看，经网关内网访问或在 AuthProperties.skipUrl 中显式添加
    }

    /**
     * 默认无需鉴权的API
     */
    public static List<String> getExculudesUrl() {
        return exculudesUrl;
    }


}
