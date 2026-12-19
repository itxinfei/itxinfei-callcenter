package com.itxinfei.callcenter.platform.auth.config.interceptor;

import jakarta.annotation.Nonnull;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.servlet.HandlerInterceptor;
import com.itxinfei.callcenter.platform.auth.config.data.SystemClient;
import com.itxinfei.callcenter.platform.auth.dto.UserInfo;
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
 * @author itxinfei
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

        boolean isSkip = clientCodes.stream()
                .filter(client -> isIntercept(client,request))
                .map(client -> Boolean.TRUE)
                .findFirst()
                .orElse(Boolean.FALSE);

        if (!isSkip || !validateClient()){
            // 密钥或客户端不匹配时必须终止请求；只写响应不放行，否则等于没校验
            log.warn("客户端认证失败，请求接口：{}，请求IP：{}，clientCode：{}", request.getRequestURI(), WebUtil.getIp(request), ShieldUtil.getClientCodeFromHeader());
            WebUtil.renderJson(response, R.print(HttpStatus.NOT_ACCEPTABLE.value(),"无效的客户端请求",false));
            return Boolean.FALSE;
        }
        return Boolean.TRUE;
    }

    /**
     * 验证密钥是否正确
     *
     * @author itxinfei
     * @return boolean
     **/
    private boolean validateClient() {
        return Fc.equalsValue(SystemClient.client(ShieldUtil.getClientCodeFromHeader()), ShieldUtil.getClientSecretFromHeader());
    }

    private boolean isIntercept(AuthProperties.Client client,HttpServletRequest request) {
        UserInfo user = ShieldUtil.getUser(request);

        if (client.getPath().stream().anyMatch(pattern -> antPathMatcher.match(pattern, request.getServletPath()))){
            return (Fc.notNull(user) && Fc.equalsValue(client.getCode(), user.getClientCode()) && Fc.equalsValue(client.getCode(), ShieldUtil.getClientCodeFromHeader()))
                    ||
                   (Fc.equalsValue(client.getCode(), ShieldUtil.getClientCodeFromHeader()) && (Fc.isNotBlank(request.getHeader(TokenConstant.PASS_HEADER_NAME))));
        }

        return Boolean.FALSE;
    }

}
