package com.itxinfei.callcenter.platform.auth.sentinel;

import com.alibaba.csp.sentinel.adapter.spring.webmvc_v6x.callback.RequestOriginParser;
import jakarta.servlet.http.HttpServletRequest;
import com.itxinfei.callcenter.platform.auth.utils.ShieldUtil;
import com.itxinfei.callcenter.platform.constants.StringPool;
import com.itxinfei.callcenter.platform.util.Fc;

/**
 * 设置流控 来源
 *
 * @author itxinfei（心飞为你飞）
 */
public class OriginParserHandler implements RequestOriginParser {
    @Override
    public String parseOrigin(HttpServletRequest request) {
        // 请求期客户端身份取自登录令牌；取不到（匿名/服务间调用）再退回请求头
        try {
            String clientCode = ShieldUtil.getClientCodeFromToken();
            return Fc.isBlank(clientCode) ? ShieldUtil.getClientCodeFromHeader() : clientCode;
        }catch (Exception e){
            return StringPool.EMPTY;
        }

    }
}
