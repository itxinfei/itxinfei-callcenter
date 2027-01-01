package com.itxinfei.callcenter.aster.service.support;

import java.util.Map;

/**
 * 租户设置读取口（tb_core_tenant.config JSON）。
 *
 * <p>抽成接口是为了让使用方（录音告知音、后续计费/合规配置）不直接依赖静态缓存工具，
 * 便于单测注入固定配置；生产实现走 system 服务 Feign + Redis 缓存。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
public interface TenantConfigReader {

    /**
     * 读取指定租户的设置项。
     *
     * @param tenantCode 租户编码
     * @return 设置键值；租户不存在或读取失败返回空 Map（调用方一律按缺省口径处理）
     */
    Map<String, String> read(String tenantCode);
}
