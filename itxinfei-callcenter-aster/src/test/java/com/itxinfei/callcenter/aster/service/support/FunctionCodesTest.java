package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.platform.auth.utils.ShieldUtil;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 功能码判定（C4）：超管放行、按角色取码、取不到一律拒绝——宁可拒不可放。
 *
 * <p>判权口抽成 {@link FunctionCodeProvider}，本类只钉「上下文 → 取码 → 放行/拒绝」的口径，
 * 不碰 system Feign 与 Redis（见 SystemFunctionCodeProvider）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
class FunctionCodesTest {

    private final FunctionCodeProvider provider = mock(FunctionCodeProvider.class);
    private final FunctionCodes functionCodes = new FunctionCodes(provider);

    @Test
    void rootBypassesProvider() {
        try (MockedStatic<ShieldUtil> shield = mockStatic(ShieldUtil.class)) {
            shield.when(ShieldUtil::isRoot).thenReturn(true);

            assertThat(functionCodes.canPlainPhone()).isTrue();
            assertThat(functionCodes.canExport()).isTrue();
            verifyNoInteractions(provider);
        }
    }

    @Test
    void grantedCodeAllowsPlainTextAndExport() {
        try (MockedStatic<ShieldUtil> shield = mockStatic(ShieldUtil.class)) {
            shield.when(ShieldUtil::isRoot).thenReturn(false);
            shield.when(ShieldUtil::getUserRole).thenReturn(List.of(7L));
            shield.when(ShieldUtil::getClientCode).thenReturn("c1");
            when(provider.listByRole(List.of(7L), "c1"))
                    .thenReturn(List.of("cdr:phone:plain", "cdr:export"));

            assertThat(functionCodes.canPlainPhone()).isTrue();
            assertThat(functionCodes.canExport()).isTrue();
        }
    }

    @Test
    void missingCodeDenies() {
        try (MockedStatic<ShieldUtil> shield = mockStatic(ShieldUtil.class)) {
            shield.when(ShieldUtil::isRoot).thenReturn(false);
            shield.when(ShieldUtil::getUserRole).thenReturn(List.of(7L));
            shield.when(ShieldUtil::getClientCode).thenReturn("c1");
            when(provider.listByRole(List.of(7L), "c1")).thenReturn(List.of("OTHER_CODE"));

            assertThat(functionCodes.canPlainPhone()).isFalse();
            assertThat(functionCodes.canExport()).isFalse();
        }
    }

    @Test
    void blankCodeDeniesWithoutQuery() {
        try (MockedStatic<ShieldUtil> shield = mockStatic(ShieldUtil.class)) {
            shield.when(ShieldUtil::isRoot).thenReturn(false);
            shield.when(ShieldUtil::getUserRole).thenReturn(List.of(7L));
            shield.when(ShieldUtil::getClientCode).thenReturn("c1");

            assertThat(functionCodes.has(" ")).isFalse();
            verifyNoInteractions(provider);
        }
    }

    @Test
    void anonymousContextDeniesWithoutQuery() {
        try (MockedStatic<ShieldUtil> shield = mockStatic(ShieldUtil.class)) {
            shield.when(ShieldUtil::isRoot).thenReturn(false);
            // 未登录/定时任务上下文：拿不到用户与客户端，直接拒，不发 RPC
            shield.when(ShieldUtil::getUserRole).thenReturn(null);
            shield.when(ShieldUtil::getClientCode).thenReturn("");

            assertThat(functionCodes.canExport()).isFalse();
            verifyNoInteractions(provider);
        }
    }

    @Test
    void providerFailureDeniesInsteadOfLeaking() {
        try (MockedStatic<ShieldUtil> shield = mockStatic(ShieldUtil.class)) {
            shield.when(ShieldUtil::isRoot).thenReturn(false);
            shield.when(ShieldUtil::getUserRole).thenReturn(List.of(7L));
            shield.when(ShieldUtil::getClientCode).thenReturn("c1");
            when(provider.listByRole(List.of(7L), "c1")).thenThrow(new IllegalStateException("system down"));

            assertThat(functionCodes.canPlainPhone()).isFalse();
        }
    }
}
