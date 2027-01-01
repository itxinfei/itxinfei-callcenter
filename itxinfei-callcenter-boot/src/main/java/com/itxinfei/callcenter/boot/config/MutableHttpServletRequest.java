package com.itxinfei.callcenter.boot.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import java.util.*;

/**
 * @author itxinfei（心飞为你飞）
 */
public final class MutableHttpServletRequest extends HttpServletRequestWrapper {
    /** 移除哨兵：客户端传入的信任头先剥掉，只能由服务端鉴权后写入，避免伪造值穿透到下游 */
    private static final String REMOVED_HEADER = "@@removed@@";

    private final Map<String, String> customHeaders;

    public MutableHttpServletRequest(HttpServletRequest request){
        super(request);
        this.customHeaders = new HashMap<>();
    }

    public void putHeader(String name, String value){
        this.customHeaders.put(name, value);
    }

    /** 显式移除：getHeader 返回 null 且不回落原请求，名字也不再出现在 getHeaderNames */
    public void removeHeader(String name){
        this.customHeaders.put(name, REMOVED_HEADER);
    }

    @Override
    public String getHeader(String name) {
        String headerValue = customHeaders.get(name);

        if (headerValue == null){
            return ((HttpServletRequest) getRequest()).getHeader(name);
        }
        return REMOVED_HEADER.equals(headerValue) ? null : headerValue;
    }

    @Override
    public Enumeration<String> getHeaderNames() {
        if (customHeaders.isEmpty()) {
            return super.getHeaderNames();
        }

        Set<String> set = new HashSet<>();
        customHeaders.forEach((name, value) -> {
            if (!REMOVED_HEADER.equals(value)) {
                set.add(name);
            }
        });
        // 添加原请求 header，被显式移除的名字不再暴露
        Enumeration<String> e = ((HttpServletRequest) getRequest()).getHeaderNames();
        while (e.hasMoreElements()) {
            String n = e.nextElement();
            if (!REMOVED_HEADER.equals(customHeaders.get(n))) {
                set.add(n);
            }
        }

        return Collections.enumeration(set);
    }
}
