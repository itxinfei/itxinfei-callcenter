package com.itxinfei.callcenter.platform.auth.utils;

import com.itxinfei.callcenter.platform.util.Fc;

import java.nio.charset.StandardCharsets;

/**
 * JWT 签名密钥持有者。
 *
 * <p>密钥不再硬编码在常量里，由 {@code itxinfei-callcenter.jwt.secret}（推荐环境变量 {@code ITXINFEI_CALLCENTER_JWT_SECRET}）
 * 在启动时注入；未配置直接阻止启动，避免带默认密钥上线。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
public final class JwtSecrets {

    private static volatile byte[] KEY;

    private JwtSecrets() {
    }

    /**
     * 初始化签名密钥；空值视为配置缺失，抛出异常阻止启动。
     */
    public static void init(String secret) {
        if (Fc.isBlank(secret)) {
            throw new IllegalStateException(
                    "缺少 JWT 签名密钥：请配置环境变量 ITXINFEI_CALLCENTER_JWT_SECRET（itxinfei-callcenter.jwt.secret），长度建议 >= 32 位随机串");
        }
        KEY = secret.trim().getBytes(StandardCharsets.UTF_8);
    }

    public static byte[] key() {
        byte[] local = KEY;
        if (local == null) {
            throw new IllegalStateException("JWT 签名密钥未初始化，请检查 itxinfei-callcenter.jwt.secret 配置");
        }
        return local;
    }
}
