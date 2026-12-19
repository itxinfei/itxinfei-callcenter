package com.itxinfei.callcenter.platform.boot.xss;

import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.StringUtil;
import com.itxinfei.callcenter.platform.util.XssInjectionUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

import java.util.Set;

/**
 * XSS 请求包装器：重写参数与请求头读取，逐个做注入字符过滤。
 *
 * @author itxinfei
 */
public class XssHttpServletRequestWrapper extends HttpServletRequestWrapper {

    private static final String HTML = "html";

    /** 标准请求头（与 jpower Header 枚举同口径），这些头做名字过滤但值不再过滤 */
    private static final Set<String> STANDARD_HEADERS = Set.of(
            "Date", "Connection", "MIME-Version", "Trailer", "Transfer-Encoding",
            "Upgrade", "Via", "Cache-Control", "Pragma", "Content-Type", "Host",
            "Referer", "Origin", "User-Agent", "Accept", "Accept-Language",
            "Accept-Encoding", "Accept-Charset", "Cookie", "Content-Length",
            "WWW-Authenticate", "Set-Cookie", "Content-Encoding",
            "Content-Disposition", "ETag", "Location");

    private final HttpServletRequest originalRequest;

    private final boolean isIncludeRichText;

    XssHttpServletRequestWrapper(HttpServletRequest request, boolean isIncludeRichText) {
        super(request);
        this.originalRequest = request;
        this.isIncludeRichText = isIncludeRichText;
    }

    @Override
    public String getParameter(String name) {
        if (StringUtil.contains(name, HTML) && isIncludeRichText) {
            return super.getParameter(name);
        }
        name = XssInjectionUtil.filter(name);
        String value = super.getParameter(name);
        if (Fc.isNotBlank(value)) {
            value = XssInjectionUtil.filter(value);
            if (StringUtil.equals(value, "null") || StringUtil.equals(value, "undefined")) {
                value = null;
            }
        }
        return value;
    }

    @Override
    public String[] getParameterValues(String name) {
        String[] values = super.getParameterValues(name);
        if (values != null) {
            for (int i = 0; i < values.length; i++) {
                values[i] = XssInjectionUtil.filter(values[i]);
            }
        }
        return values;
    }

    @Override
    public String getHeader(String name) {
        if (Fc.equalsValue("itxinfei-callcenter-auth-pass", name)
                || Fc.equalsValue("data-scope", name)
                || Fc.equalsValue("Authorization", name)) {
            return super.getHeader(name);
        }
        name = XssInjectionUtil.filter(name);
        String value = super.getHeader(name);
        if (Fc.isNotBlank(value) && !STANDARD_HEADERS.contains(name)) {
            value = XssInjectionUtil.filter(value);
            if (StringUtil.equals(value, "null") || StringUtil.equals(value, "undefined")) {
                value = null;
            }
        }
        return value;
    }

    public static HttpServletRequest getOriginalRequest(HttpServletRequest request) {
        if (request instanceof XssHttpServletRequestWrapper wrapper) {
            return wrapper.getOriginalRequest();
        }
        return request;
    }

    public HttpServletRequest getOriginalRequest() {
        return originalRequest;
    }
}
