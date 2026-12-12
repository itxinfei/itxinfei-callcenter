package com.itxinfei.callcenter.gateway.gateway.utils;

import java.util.ArrayList;
import java.util.List;

/**
 * @ClassName ExculdesUrl
 * @Description 网关鉴权放行路径清单（免登录白名单）
 * @Author 郭丁志
 * @Date 2020/8/30 0030 23:45
 * @Version 1.0
 */
public class ExculdesUrl {

    private static List<String> exculudesUrl = new ArrayList<>();

    static {
        exculudesUrl.add("/auth/**");
        exculudesUrl.add("/v3/api-docs-ext/**");
        exculudesUrl.add("/v3/api-docs/**");
        exculudesUrl.add("/all/restful");
        exculudesUrl.add("/core/system/configure");
		exculudesUrl.add("/core/tenant/configure");
    }

    /**
     * 默认无需鉴权的API
     */
    public static List<String> getExculudesUrl() {
        return exculudesUrl;
    }


}
