package com.itxinfei.callcenter.boot.config;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.collection.ListUtil;
import com.alibaba.fastjson2.JSON;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import com.itxinfei.callcenter.common.constants.AppConstant;
import com.itxinfei.callcenter.common.constants.CacheNames;
import com.itxinfei.callcenter.common.guard.InternalApiGuard;
import com.itxinfei.callcenter.platform.auth.dto.UserInfo;
import com.itxinfei.callcenter.platform.auth.properties.AuthDefExculdesUrl;
import com.itxinfei.callcenter.platform.auth.properties.AuthProperties;
import com.itxinfei.callcenter.platform.auth.utils.JwtUtil;
import com.itxinfei.callcenter.platform.auth.utils.ShieldUtil;
import com.itxinfei.callcenter.platform.auth.utils.constant.RoleConstant;
import com.itxinfei.callcenter.platform.dbs.datascope.DataScope;
import com.itxinfei.callcenter.platform.deploy.property.CallcenterProperties;
import com.itxinfei.callcenter.platform.redis.cache.RedisService;
import com.itxinfei.callcenter.platform.constants.CallcenterConstants;
import com.itxinfei.callcenter.platform.constants.StringPool;
import com.itxinfei.callcenter.platform.constants.TokenConstant;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.BeanUtil;
import com.itxinfei.callcenter.platform.util.ChainMap;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.WebUtil;
import com.itxinfei.callcenter.system.api.dto.DataScopeDTO;
import com.itxinfei.callcenter.system.service.role.CoreDataScopeService;
import com.itxinfei.callcenter.system.service.role.CoreFunctionService;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static com.itxinfei.callcenter.platform.auth.utils.constant.RoleConstant.ANONYMOUS_ID;
import static com.itxinfei.callcenter.platform.auth.utils.constant.RoleConstant.ROOT_ID;
import static com.itxinfei.callcenter.platform.constants.CallcenterConstants.HEADER_MENU;


/**
 * @ClassName AuthFilter
 * @Description BOOT项目鉴权登录
 * @Author itxinfei
 * @Date 2020-08-31 16:13
 * @Version 1.0
 */
@RequiredArgsConstructor
@Component
@Order(999)
@Slf4j
public class AuthFilter implements Filter {

    private final RedisService redisUtil;
    private final AuthProperties authProperties;
    private final CallcenterProperties callcenterProperties;
    private final CoreDataScopeService dataScopeService;
    private final CoreFunctionService coreFunctionService;

    private final AntPathMatcher antPathMatcher = new AntPathMatcher();

    /** 测试环境是否需要进行权限验证 **/
    @Value("${itxinfei-callcenter.test.is-login:false}")
    private boolean isLogin;

    /** 是否允许开发/测试环境跳过鉴权，默认关闭，避免环境标识决定安全策略 **/
    @Value("${itxinfei-callcenter.auth.dev-bypass:false}")
    private boolean devBypass;

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest)request;
        // 信任头（pass/data-scope）客户端可伪造：进入鉴权前先剥掉，只能由本过滤器按令牌结果写入
        httpRequest = stripTrustedHeaders(httpRequest);
//        仅在显式开启 dev-bypass 时，开发/测试环境才跳过鉴权；默认强制走令牌校验
        if (devBypass && (Fc.equals(callcenterProperties.getEnv(), CallcenterConstants.DEV_CODE) || (Fc.equals(callcenterProperties.getEnv(), CallcenterConstants.TEST_CODE) && Fc.equals(isLogin,false)))){
            chain.doFilter(httpRequest, response);
            return;
        }

        String currentPath = httpRequest.getServletPath();

        //不鉴权得URL
        if (isSkip(currentPath)){
            chain.doFilter(httpRequest, response);
            return;
        }

        String token = JwtUtil.getToken(httpRequest);
        if (Fc.isNotBlank(token)){

            if (!redisUtil.exist(CacheNames.TOKEN_URL_KEY + token)){
                // DEC-05：响应体与 HTTP 状态统一为 401（网关侧早已是 401，这里原来 body 用 407 属漂移）
                R<String> responseData = R.print(HttpStatus.UNAUTHORIZED.value(),"令牌已过期，请重新登录",false);
				((HttpServletResponse) response).setStatus(HttpStatus.UNAUTHORIZED.value());
                WebUtil.renderJson((HttpServletResponse) response,responseData);
                return;
            }

            UserInfo user = ShieldUtil.getUser(httpRequest);
            if (Fc.isNull(user) || !isAuthByToken(token, currentPath)) {
                R<String> responseData = R.print(HttpStatus.FORBIDDEN.value(),"请求未授权",false);
                ((HttpServletResponse) response).setStatus(HttpStatus.FORBIDDEN.value());
                WebUtil.renderJson((HttpServletResponse) response,responseData);
                return;
            }

            Object dataAuth = redisUtil.valueOps().get(CacheNames.TOKEN_DATA_SCOPE_KEY + token);
            Map<String,List> map = Fc.isNull(dataAuth) ? ChainMap.<String,List>create().build() : (Map<String, List>) dataAuth;
            chain.doFilter(addHeader(httpRequest, StringPool.EMPTY, JSON.toJSONString(map.getOrDefault(httpRequest.getHeader(HEADER_MENU), ListUtil.empty()))), response);
            return;
        }else {
            //白名单：只认对端真实地址；不能取 X-Forwarded-For/X-Real-IP 等可伪造头，否则配了白名单等于公网后门
            String ip = httpRequest.getRemoteAddr();
            if (Fc.contains(authProperties.getWhileIp(),ip)){
                chain.doFilter(addHeader(httpRequest,ip, StringPool.EMPTY), response);
                return;
            }

            //匿名用户
            String clientCode = resolveClientCode();
            if (Fc.isBlank(clientCode)) {
                R<String> responseData = R.print(HttpStatus.UNAUTHORIZED.value(),"缺失令牌，鉴权失败",false);
                ((HttpServletResponse) response).setStatus(HttpStatus.UNAUTHORIZED.value());
                WebUtil.renderJson((HttpServletResponse) response,responseData);
                return;
            }
            List<String> listUrl = coreFunctionService.getUrlsByRoleIds(Collections.singletonList(ANONYMOUS_ID), clientCode);
            if(isAuth(listUrl, currentPath)){

                String menuCode = httpRequest.getHeader(HEADER_MENU);
                List<DataScope> dataScopes = null;
                if (Fc.isNotBlank(menuCode)){
                    List<DataScopeDTO> list = dataScopeService.getDataScopeByRoleAndMenu(Collections.singletonList(RoleConstant.ANONYMOUS_ID), menuCode);
                    dataScopes = BeanUtil.copyToList(list,DataScope.class);
                }

                chain.doFilter(addHeader(httpRequest, RoleConstant.ANONYMOUS, Fc.isNotEmpty(dataScopes)?JSON.toJSONString(dataScopes):StringPool.EMPTY), response);
                return;
            }
        }

        R<String> responseData = R.print(HttpStatus.UNAUTHORIZED.value(),"缺失令牌，鉴权失败",false);
        ((HttpServletResponse) response).setStatus(HttpStatus.UNAUTHORIZED.value());
        WebUtil.renderJson((HttpServletResponse) response,responseData);

    }

    /**
     * 解析客户端信息；未携带客户端请求头时返回 null，避免匿名接口鉴权抛 500
     */
    private String resolveClientCode() {
        try {
            return ShieldUtil.getClientCodeFromHeader();
        } catch (IllegalArgumentException e) {
            log.debug("请求未携带客户端信息，跳过匿名接口匹配: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 是否拥有权限
     * @Author 心飞为你飞
     * @param token TOKEN
     * @param currentPath 请求地址
     * @return boolean
     **/
    private boolean isAuthByToken(String token,String currentPath){
        Object o = redisUtil.valueOps().get(CacheNames.TOKEN_URL_KEY + token);
        List<String> listUrl = Fc.isNull(o)?new ArrayList<>():(List<String>) o;
        return isAuth(listUrl, currentPath);
    }

    /**
     * 是否拥有权限
     * @Author 心飞为你飞
     * @param listUrl url
     * @param currentPath 请求地址
     * @return boolean
     **/
    private boolean isAuth(List<String> listUrl,String currentPath){
        if (CollUtil.safeContains(ShieldUtil.getUserRole(), ROOT_ID)){
            return Boolean.TRUE;
        }
        // BOOT模式下，去除请求路径中的服务前缀，以便与数据库中存储的权限URL匹配
        String normalizedPath = AppConstant.stripServicePrefix(currentPath);
        // 内部服务间接口（@FeignClient 暴露 + /log/save*Log）只放行平台超级管理员；
        // 租户角色常持 /** 通配授权，不拦即可跨租户调用内部接口（批 79 实测：租户令牌可下载任意录音）
        if (InternalApiGuard.isInternal(normalizedPath)) {
            return Boolean.FALSE;
        }
        return listUrl.stream().anyMatch(pattern -> antPathMatcher.match(pattern, normalizedPath));
    }

    private boolean isSkip(String path) {
        // BOOT模式下去除服务前缀，统一使用无前缀路径匹配跳过规则
        String normalizedPath = AppConstant.stripServicePrefix(path);
        return AuthDefExculdesUrl.getExculudesUrl().stream().anyMatch(pattern -> antPathMatcher.match(pattern, normalizedPath))
                || authProperties.getSkipUrl().stream().anyMatch(pattern -> antPathMatcher.match(pattern, normalizedPath));
    }

    /**
     * 剥离客户端传入的信任头：pass/data-scope 只允许服务端鉴权后写入，避免伪造值直达下游或透传给 Feign
     */
    private HttpServletRequest stripTrustedHeaders(HttpServletRequest request) {
        MutableHttpServletRequest mutableRequest = new MutableHttpServletRequest(request);
        mutableRequest.removeHeader(TokenConstant.PASS_HEADER_NAME);
        mutableRequest.removeHeader(TokenConstant.DATA_SCOPE_NAME);
        return mutableRequest;
    }

    private ServletRequest addHeader(HttpServletRequest request,String value, String dataScope) {
        MutableHttpServletRequest mutableRequest = new MutableHttpServletRequest(request);
        mutableRequest.putHeader(TokenConstant.PASS_HEADER_NAME, value);
        mutableRequest.putHeader(TokenConstant.DATA_SCOPE_NAME,dataScope);
        return mutableRequest;
    }

}
