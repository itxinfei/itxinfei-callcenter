package com.itxinfei.callcenter.aster.service.support;

import java.util.List;

/**
 * 功能码查询口：按「客户端 + 角色」取当前可用的功能码（tb_core_function.code）。
 *
 * <p>抽接口是为了让判权逻辑可测、可替换实现；生产实现走 system 服务 Feign + Redis 缓存。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
public interface FunctionCodeProvider {

    /**
     * 查询角色持有的功能码。
     *
     * @param roleIds    角色ID
     * @param clientCode 客户端编码
     * @return 功能码列表；入参不全或查询失败返回空列表（调用方一律按"无权限"降级）
     */
    List<String> listByRole(List<Long> roleIds, String clientCode);
}
