package com.itxinfei.callcenter.platform.log.apm;

import com.google.common.collect.ImmutableSet;
import com.itxinfei.callcenter.platform.util.ExceptionUtil;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.StringUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.skywalking.apm.toolkit.trace.ActiveSpan;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Skywalking HTTP 信息采集过滤器：把请求头、参数、请求体、响应体写入链路标签。
 *
 * @author itxinfei（心飞为你飞）
 */
public class SkywalkingHttpInfoFilter extends HttpFilter {

    private static final Logger log = LoggerFactory.getLogger(SkywalkingHttpInfoFilter.class);

    /** 请求体缓存上限 1MB */
    private static final int MAX_CONTENT_LENGTH = 1048576;

    private static final Set<String> IGNORED_HEADERS = ImmutableSet.of(
                    "CONTENT-TYPE", "USER-AGENT", "ACCEPT", "CACHE-CONTROL", "POSTMAN-TOKEN", "HOST",
                    "ACCEPT-ENCODING", "CONNECTION", "CONTENT-LENGTH")
            .stream()
            .collect(Collectors.toSet());

    private final SkywalkingApmProperties apmProperties;

    public SkywalkingHttpInfoFilter(SkywalkingApmProperties apmProperties) {
        this.apmProperties = apmProperties;
    }

    @Override
    public void doFilter(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (!apmProperties.isEnable()) {
            chain.doFilter(request, response);
            return;
        }
        if (request.isAsyncStarted()) {
            chain.doFilter(request, response);
            return;
        }
        if (excludeUrl(apmProperties.getExcludes(), request.getServletPath())) {
            chain.doFilter(request, response);
            return;
        }
        String accept = request.getHeader("Accept");
        if (Fc.isNotBlank(accept) && accept.contains("text/event-stream")) {
            chain.doFilter(request, response);
            return;
        }

        ContentCachingRequestWrapper requestWrapper = new ContentCachingRequestWrapper(request, MAX_CONTENT_LENGTH);
        ContentCachingResponseWrapper responseWrapper = new ContentCachingResponseWrapper(response);
        try {
            chain.doFilter(requestWrapper, responseWrapper);

            StringBuilder headers = new StringBuilder();
            Enumeration<String> headerNames = request.getHeaderNames();
            while (headerNames != null && headerNames.hasMoreElements()) {
                String name = headerNames.nextElement();
                if (IGNORED_HEADERS.contains(name.toUpperCase())) {
                    continue;
                }
                headers.append(" -H").append(name).append(":").append(request.getHeader(name)).append(" |");
            }
            ActiveSpan.tag("请求头", headers.toString());

            StringBuilder params = new StringBuilder();
            request.getParameterMap().forEach((name, values) ->
                    params.append(" -P").append(name).append(":").append(Arrays.toString(values)).append(" |"));
            String requestBody = new String(requestWrapper.getContentAsByteArray(), StandardCharsets.UTF_8);
            if (Fc.isNotBlank(requestBody)) {
                params.append(" -B").append(requestBody);
            }
            ActiveSpan.tag("请求参数", params.toString());

            String responseBody = new String(responseWrapper.getContentAsByteArray(), StandardCharsets.UTF_8);
            ActiveSpan.tag("响应数据", responseBody);
        } catch (Exception e) {
            log.error("fail to build http log:{}", ExceptionUtil.getStackTraceAsString(e));
        } finally {
            responseWrapper.copyBodyToResponse();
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
