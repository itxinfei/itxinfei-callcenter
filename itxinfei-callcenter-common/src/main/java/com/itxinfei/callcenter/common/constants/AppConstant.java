package com.itxinfei.callcenter.common.constants;

import com.itxinfei.callcenter.platform.constants.ClientNameConstant;
import com.itxinfei.callcenter.platform.constants.LogConstant;
import lombok.Data;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 服务名常量
 *
 * @author itxinfei（心飞为你飞）
 **/
@Data
public class AppConstant implements LogConstant, ClientNameConstant {

    /** 项目名称 **/
    public static final String ITXINFEI_CALLCENTER = "itxinfei-callcenter";

    /** spring boot admin **/
    public static final String ITXINFEI_CALLCENTER_ADMIN = ITXINFEI_CALLCENTER + "-admin";

    /** swagger聚合文档 **/
    public static final String ITXINFEI_CALLCENTER_DOC = ITXINFEI_CALLCENTER + "-doc";

    /** 日志服务 **/
    public static final String ITXINFEI_CALLCENTER_LOG = ITXINFEI_CALLCENTER + "-log";

    /** 网关模块名称 **/
    public static final String ITXINFEI_CALLCENTER_GATEWAY = ITXINFEI_CALLCENTER + "-gateway";

    /** 系统模块名称 **/
    public static final String ITXINFEI_CALLCENTER_SYSTEM = ITXINFEI_CALLCENTER + "-system";

    /** 鉴权模块 **/
    public static final String ITXINFEI_CALLCENTER_AUTH = ITXINFEI_CALLCENTER + "-auth";

    /** 用户模块 **/
    public static final String ITXINFEI_CALLCENTER_USER = ITXINFEI_CALLCENTER + "-user";

    /** 文件模块名称 **/
    public static final String ITXINFEI_CALLCENTER_RESOURCE = ITXINFEI_CALLCENTER + "-resource";

    /** 呼叫中心模块名称 **/
    public static final String ITXINFEI_CALLCENTER_SMART_ASTER = ITXINFEI_CALLCENTER+"-aster";
    /** MAXKB模块名称 **/
    public static final String ITXINFEI_CALLCENTER_SMART_MAXKB = ITXINFEI_CALLCENTER+"-maxkb";

    /**
     * 单体模块
     **/
    public static final String ITXINFEI_CALLCENTER_BOOT = ITXINFEI_CALLCENTER + "-boot";

    /**
     * BOOT模式下服务前缀与包名的映射关系。
     * key: 包名前缀（用于匹配Controller所在包）
     * value: 对应的URL路径前缀（服务名称）
     */
    public static final Map<String, String> SERVICE_PREFIX_MAP;

    static {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("com.itxinfei.callcenter.system", ITXINFEI_CALLCENTER_SYSTEM);
        map.put("com.itxinfei.callcenter.user", ITXINFEI_CALLCENTER_USER);
        map.put("com.itxinfei.callcenter.resource", ITXINFEI_CALLCENTER_RESOURCE);
        map.put("com.itxinfei.callcenter.log", ITXINFEI_CALLCENTER_LOG);
        map.put("com.itxinfei.callcenter.auth", ITXINFEI_CALLCENTER_AUTH);
        map.put("com.itxinfei.callcenter.aster", ITXINFEI_CALLCENTER_SMART_ASTER);
        map.put("com.itxinfei.callcenter.maxkb", ITXINFEI_CALLCENTER_SMART_MAXKB);
        SERVICE_PREFIX_MAP = Collections.unmodifiableMap(map);
    }

    /**
     * 从请求路径中去除BOOT模式下的服务前缀。
     * 用于BOOT模式下将实际请求路径（如 /itxinfei-callcenter-system/core/xxx）
     * 转换为权限匹配路径（如 /core/xxx），以便与数据库中存储的权限URL匹配。
     *
     * @param path 原始请求路径
     * @return 去除服务前缀后的路径
     */
    public static String stripServicePrefix(String path) {
        if (path == null || path.isEmpty()) {
            return path;
        }
        for (String prefix : SERVICE_PREFIX_MAP.values()) {
            String prefixWithSlash = "/" + prefix;
            // 必须整体命中「/itxinfei-callcenter-xxx/」这一段：否则 /itxinfei-callcenter-systemx/core 会被误剥成 x/core
            if (path.startsWith(prefixWithSlash + "/")) {
                return path.substring(prefixWithSlash.length());
            }
        }
        return path;
    }

    @Override
    public String getCallcenterLog() {
        return ITXINFEI_CALLCENTER_LOG;
    }

    @Override
    public String getCallcenterSystem() {
        return ITXINFEI_CALLCENTER_SYSTEM;
    }
}
