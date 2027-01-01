package com.itxinfei.callcenter.platform.auth.config.interceptor;

import jakarta.annotation.Nonnull;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.servlet.HandlerInterceptor;
import com.itxinfei.callcenter.platform.auth.properties.AuthProperties;
import com.itxinfei.callcenter.platform.auth.utils.ShieldUtil;
import com.itxinfei.callcenter.platform.constants.TokenConstant;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.WebUtil;

import java.util.List;

/**
 * 客户端拦截器
 *
 * @author itxinfei（心飞为你飞）
 **/
@Slf4j
@AllArgsConstructor
public class ClientInterceptor implements HandlerInterceptor {

    private final List<AuthProperties.Client> clientCodes;
    private final List<String> skipUrls;

    private final AntPathMatcher antPathMatcher = new AntPathMatcher();

    @Override
    public boolean preHandle(@Nonnull HttpServletRequest request, @Nonnull HttpServletResponse response, @Nonnull Object handler){
        //放行接口不拦截
        if (skipUrls.stream().anyMatch(pattern -> antPathMatcher.match(pattern, request.getServletPath()))){
            return Boolean.TRUE;
        }

        // 未配置「按客户端管制的路径」时不介入（默认口径）
        if (clientCodes == null || clientCodes.isEmpty()) {
            return Boolean.TRUE;
        }

        // 请求期客户端身份取自登录令牌，不再依赖每个请求携带 itxinfei-callcenter-auth 头
        String tokenClient = ShieldUtil.getClientCodeFromToken();
        for (AuthProperties.Client client : clientCodes) {
            if (client.getPath() == null || client.getPath().isEmpty()) {
                continue;
            }
            boolean pathMatched = client.getPath().stream()
                    .anyMatch(pattern -> antPathMatcher.match(pattern, request.getServletPath()));
            if (!pathMatched) {
                continue;
            }
            // 命中管制路径：令牌所属客户端必须与配置一致；服务间内部调用走信任头放行
            if (Fc.equalsValue(client.getCode(), tokenClient)
                    || Fc.isNotBlank(request.getHeader(TokenConstant.PASS_HEADER_NAME))) {
                return Boolean.TRUE;
            }
            log.warn("客户端认证失败，请求接口：{}，请求IP：{}，要求clientCode：{}，令牌clientCode：{}",
                    request.getRequestURI(), WebUtil.getIp(request), client.getCode(), tokenClient);
            WebUtil.renderJson(response, R.print(HttpStatus.NOT_ACCEPTABLE.value(),"无效的客户端请求",false));
            return Boolean.FALSE;
        }
        return Boolean.TRUE;
    }

}
