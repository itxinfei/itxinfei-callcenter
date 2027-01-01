package com.itxinfei.callcenter.platform.boot.xss;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * XSS 过滤配置
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@ConfigurationProperties(prefix = "itxinfei-callcenter.xss")
public class XssProperties {

    /** 是否开启过滤 */
    private Boolean enable = true;

    /** 是否包含富文本 */
    private Boolean isIncludeRichText = false;

    /** 额外排除路径 */
    private List<String> excludes = new ArrayList<>();

    /** 默认排除路径 */
    private static final List<String> defaultExcludes = Arrays.asList(
            "/v3/api-docs-ext/**",
            "/v3/api-docs/**",
            "/swagger-resources/**",
            "/doc.html",
            "/webjars/**",
            "/druid/**",
            "/core/dataScope/update",
            "/core/dataScope/add"
    );

    public static List<String> getDefaultExcludes() {
        return defaultExcludes;
    }
}
