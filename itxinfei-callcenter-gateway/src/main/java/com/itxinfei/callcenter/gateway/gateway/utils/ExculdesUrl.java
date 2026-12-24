package com.itxinfei.callcenter.gateway.gateway.utils;

import java.util.ArrayList;
import java.util.List;

/**
 * @ClassName ExculdesUrl
 * @Description 网关鉴权放行路径清单（免登录白名单）
 * @Author itxinfei
 * @Date 2020/8/30 0030 23:45
 * @Version 1.0
 */
public class ExculdesUrl {

    private static List<String> exculudesUrl = new ArrayList<>();

    /**
     * 口径与单体形态 {@code AuthDefExculdesUrl} 逐条一致，改动须同步那一份。
     * <p>历史差异已收口：{@code /all/restful} 无任何 Controller 对应（jpower 遗留死条目，SEC-11 实测）；
     * swagger/druid 文档路径不再默认匿名放行（与 auth 侧同一安全决定，避免泄露全量接口清单）。
     */
    static {
        exculudesUrl.add("/auth/**");
        exculudesUrl.add("/core/system/configure");
		exculudesUrl.add("/core/tenant/configure");
		// 只放行存活探针：info 及其余端点仍需令牌（yml 仅暴露 health/info，show-details=when_authorized）
		exculudesUrl.add("/actuator/health");
    }

    /**
     * 默认无需鉴权的API
     */
    public static List<String> getExculudesUrl() {
        return exculudesUrl;
    }


}
