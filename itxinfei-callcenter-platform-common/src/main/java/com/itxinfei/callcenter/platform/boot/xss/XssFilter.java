package com.itxinfei.callcenter.platform.boot.xss;

import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.StringUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;

import java.io.IOException;
import java.util.List;

/**
 * XSS 过滤器：对请求参数与请求头做注入字符过滤，命中排除路径时放行。
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
public class XssFilter implements jakarta.servlet.Filter, Ordered {

    private final XssProperties xssProperties;

    public XssFilter(XssProperties xssProperties) {
        this.xssProperties = xssProperties;
    }

    @Override
    public void doFilter(jakarta.servlet.ServletRequest request, jakarta.servlet.ServletResponse response,
                         FilterChain chain) throws IOException, ServletException {
        if (!Boolean.TRUE.equals(xssProperties.getEnable())) {
            chain.doFilter(request, response);
            return;
        }
        if (log.isDebugEnabled()) {
            log.debug("xss filter is open");
        }
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        if (handleExcludeURL(httpRequest) || handleDefaultExcludeURL(httpRequest)) {
            chain.doFilter(request, response);
            return;
        }
        chain.doFilter(new XssHttpServletRequestWrapper(httpRequest,
                Boolean.TRUE.equals(xssProperties.getIsIncludeRichText())), response);
    }

    private boolean handleExcludeURL(HttpServletRequest request) {
        List<String> excludes = xssProperties.getExcludes();
        return excludeURL(excludes, request);
    }

    private boolean handleDefaultExcludeURL(HttpServletRequest request) {
        List<String> defaultExcludes = XssProperties.getDefaultExcludes();
        return excludeURL(defaultExcludes, request);
    }

    private boolean excludeURL(List<String> excludes, HttpServletRequest request) {
        if (Fc.isEmpty(excludes)) {
            return false;
        }
        String path = request.getServletPath();
        for (String exclude : excludes) {
            if (Fc.isNotBlank(exclude) && Fc.isNotBlank(path)
                    && !Fc.equalsValue(path, "/")
                    && StringUtil.wildcardEquals(exclude, path)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public int getOrder() {
        return Integer.MAX_VALUE - 6;
    }
}
