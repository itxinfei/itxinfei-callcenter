package com.itxinfei.callcenter.common.guard;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 内部服务间接口守卫用例：守住批 79 实测到的越权路径（租户令牌下载录音）
 *
 * @author itxinfei（心飞为你飞）
 */
class InternalApiGuardTest {

    @Test
    @DisplayName("feign 内部接口：剥前缀与带服务前缀两种形态都要拦")
    void feignPaths() {
        assertTrue(InternalApiGuard.isInternal("/feign/resource/file/getFileDetail"));
        assertTrue(InternalApiGuard.isInternal("/itxinfei-callcenter-resource/feign/resource/file/getFileDetail"));
        assertTrue(InternalApiGuard.isInternal("/feign/core/dict/getDictListByType"));
        assertTrue(InternalApiGuard.isInternal("/feign/chat/send"));
    }

    @Test
    @DisplayName("日志内部写入口：带服务前缀也要拦")
    void internalLogPaths() {
        assertTrue(InternalApiGuard.isInternal("/log/saveOperateLog"));
        assertTrue(InternalApiGuard.isInternal("/itxinfei-callcenter-log/log/saveErrorLog"));
        assertTrue(InternalApiGuard.isInternal("/log/saveLoginLog"));
    }

    @Test
    @DisplayName("业务路径不得误伤（含同前缀的日志查询页）")
    void businessPaths() {
        assertFalse(InternalApiGuard.isInternal("/core/dict/getDict/95631450064000159"));
        assertFalse(InternalApiGuard.isInternal("/cdr/page"));
        assertFalse(InternalApiGuard.isInternal("/core/file/download/2076044119983853568"));
        // 操作日志查询属业务端点，不能因为 /log 前缀被拦
        assertFalse(InternalApiGuard.isInternal("/log/operate/list"));
        assertFalse(InternalApiGuard.isInternal("/platform/tenant/page"));
        assertFalse(InternalApiGuard.isInternal("/dashboard"));
        assertFalse(InternalApiGuard.isInternal("/**"));
    }

    @Test
    @DisplayName("空值安全")
    void blankPath() {
        assertFalse(InternalApiGuard.isInternal(null));
        assertFalse(InternalApiGuard.isInternal(""));
    }
}
