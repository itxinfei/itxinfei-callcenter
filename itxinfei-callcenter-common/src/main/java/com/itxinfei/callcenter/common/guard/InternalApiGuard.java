package com.itxinfei.callcenter.common.guard;

import java.util.List;

/**
 * 内部服务间接口守卫。
 * <p>
 * 系统内各模块通过 {@code @FeignClient(path = "/feign/...")} 暴露了一批供服务内部调用的 Controller
 * （文件、短信、字典、参数、用户、会话、知识库等），另有 {@code /log/save*Log} 三个日志写入口。
 * 这些路径不参与业务功能登记（tb_core_function），一旦租户角色持有通配授权（如 TENANT_ALL_API 的 {@code /**}）
 * 就能被租户令牌直接调用，批 79 已实测到跨租户下载录音。
 * <p>
 * 因此鉴权层统一拦截：内部接口只允许平台超级管理员（ROOT_ID）经 HTTP 调用，其余一律 403。
 * BOOT 模式下 Feign 由 {@code BootFeignConfig} 替换为本地直接调用（如 aster 录音转写），不经过 HTTP，
 * 本守卫不影响内部链路。
 *
 * @author itxinfei（心飞为你飞）
 */
public final class InternalApiGuard {

    /** feign 客户端统一前缀（与各 @FeignClient(path=...) 对应），用 contains 以容忍服务前缀未被剥离的场景 */
    private static final String FEIGN_MARK = "/feign/";

    /** ops-log 模块 LogClientController 的三个内部写入口 */
    private static final List<String> INTERNAL_LOG_SUFFIXES = List.of(
            "/log/saveOperateLog",
            "/log/saveErrorLog",
            "/log/saveLoginLog");

    private InternalApiGuard() {
    }

    /**
     * 是否为内部服务间接口路径
     *
     * @param path 请求路径（网关侧已剥路由前缀，boot 侧已剥服务前缀）
     * @return true=内部接口
     */
    public static boolean isInternal(String path) {
        if (path == null || path.isEmpty()) {
            return false;
        }
        if (path.contains(FEIGN_MARK)) {
            return true;
        }
        for (String suffix : INTERNAL_LOG_SUFFIXES) {
            if (path.endsWith(suffix)) {
                return true;
            }
        }
        return false;
    }
}
