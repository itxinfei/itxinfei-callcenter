package com.itxinfei.callcenter.platform.log.filter;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.date.TimeInterval;
import com.itxinfei.callcenter.platform.log.property.CallcenterLogProperties;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.StringUtil;
import com.itxinfei.callcenter.platform.util.WebUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.List;

/**
 * 请求访问日志：开始/结束各打一行，含 URI、query、IP、状态码与耗时。
 *
 * @author itxinfei（心飞为你飞）
 */
public class RequestLoggingFilter extends HttpFilter {

    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);

    private final CallcenterLogProperties logProperties;

    public RequestLoggingFilter(CallcenterLogProperties logProperties) {
        this.logProperties = logProperties;
    }

    @Override
    protected void doFilter(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, jakarta.servlet.ServletException {
        CallcenterLogProperties.Request requestLog = logProperties.getRequest();
        if (requestLog.isEnable() && !request.isAsyncStarted()
                && !excludeUrl(requestLog.getExcludes(), request.getServletPath())) {
            log.info(">>> 请求开始 | {} {} | query={} | ip={}", request.getMethod(), request.getRequestURI(),
                    request.getQueryString(), WebUtil.getIp(request));
            TimeInterval timer = DateUtil.timer();
            timer.start();
            try {
                chain.doFilter(request, response);
            } catch (Exception | Error e) {
                log.info("<<< 请求结束 | {} {} | 状态码={} | 耗时={}", request.getMethod(), request.getRequestURI(),
                        response.getStatus(), timer.intervalPretty());
                throw e;
            }
            log.info("<<< 请求结束 | {} {} | 状态码={} | 耗时={}", request.getMethod(), request.getRequestURI(),
                    response.getStatus(), timer.intervalPretty());
        } else {
            chain.doFilter(request, response);
        }
    }

    private boolean excludeUrl(List<String> excludes, String path) {
        if (Fc.isEmpty(excludes)) {
            return false;
        }
        for (String pattern : excludes) {
            if (Fc.isNotBlank(pattern) && Fc.isNotBlank(path) && !Fc.equalsValue(path, "/")
                    && StringUtil.wildcardEquals(pattern, path)) {
                return true;
            }
        }
        return false;
    }
}
