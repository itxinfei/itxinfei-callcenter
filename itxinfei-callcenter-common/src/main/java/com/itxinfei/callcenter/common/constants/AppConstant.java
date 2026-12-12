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
 * @author mr.g
 **/
@Data
public class AppConstant implements LogConstant, ClientNameConstant {

    /** 项目名称 **/
    public static final String XFHJ = "itxinfei-callcenter";

    /** spring boot admin **/
    public static final String XFHJ_ADMIN = XFHJ + "-admin";

    /** swagger聚合文档 **/
    public static final String XFHJ_DOC = XFHJ + "-doc";

    /** 日志服务 **/
    public static final String XFHJ_LOG = XFHJ + "-log";

    /** 网关模块名称 **/
    public static final String XFHJ_GATEWAY = XFHJ + "-gateway";

    /** 系统模块名称 **/
    public static final String XFHJ_SYSTEM = XFHJ + "-system";

    /** 鉴权模块 **/
    public static final String XFHJ_AUTH = XFHJ + "-auth";

    /** 用户模块 **/
    public static final String XFHJ_USER = XFHJ + "-user";

    /** 文件模块名称 **/
    public static final String XFHJ_RESOURCE = XFHJ + "-resource";

    /** 呼叫中心模块名称 **/
    public static final String XFHJ_SMART_ASTER = XFHJ+"-aster";
    /** MAXKB模块名称 **/
    public static final String XFHJ_SMART_MAXKB = XFHJ+"-maxkb";

    /**
     * 单体模块
     **/
    public static final String XFHJ_BOOT = XFHJ + "-boot";

    /**
     * BOOT模式下服务前缀与包名的映射关系。
     * key: 包名前缀（用于匹配Controller所在包）
     * value: 对应的URL路径前缀（服务名称）
     */
    public static final Map<String, String> SERVICE_PREFIX_MAP;

    static {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("com.itxinfei.callcenter.system", XFHJ_SYSTEM);
        map.put("com.itxinfei.callcenter.user", XFHJ_USER);
        map.put("com.itxinfei.callcenter.resource", XFHJ_RESOURCE);
        map.put("com.itxinfei.callcenter.log", XFHJ_LOG);
        map.put("com.itxinfei.callcenter.auth", XFHJ_AUTH);
        map.put("com.itxinfei.callcenter.aster", XFHJ_SMART_ASTER);
        map.put("com.itxinfei.callcenter.maxkb", XFHJ_SMART_MAXKB);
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
    public String getXfhjLog() {
        return XFHJ_LOG;
    }

    @Override
    public String getXfhjSystem() {
        return XFHJ_SYSTEM;
    }
}
