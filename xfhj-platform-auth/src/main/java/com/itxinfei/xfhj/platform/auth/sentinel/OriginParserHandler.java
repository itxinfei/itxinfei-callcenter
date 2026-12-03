package com.itxinfei.xfhj.platform.auth.sentinel;

import com.alibaba.csp.sentinel.adapter.spring.webmvc_v6x.callback.RequestOriginParser;
import jakarta.servlet.http.HttpServletRequest;
import com.itxinfei.xfhj.platform.auth.utils.ShieldUtil;
import com.itxinfei.xfhj.platform.constants.StringPool;

/**
 * 设置流控 来源
 *
 * @author mr.g
 */
public class OriginParserHandler implements RequestOriginParser {
    @Override
    public String parseOrigin(HttpServletRequest request) {
        try {
            return ShieldUtil.getClientCodeFromHeader();
        }catch (Exception e){
            return StringPool.EMPTY;
        }

    }
}
