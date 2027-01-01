package com.itxinfei.callcenter.platform.auth.properties;

import com.itxinfei.callcenter.platform.auth.utils.JwtSecrets;
import jakarta.annotation.PostConstruct;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT 签名密钥配置：itxinfei-callcenter.jwt.secret，推荐经环境变量 ITXINFEI_CALLCENTER_JWT_SECRET 注入。
 * 未配置时启动失败，避免使用任何内置默认密钥。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@ConfigurationProperties(prefix = "itxinfei-callcenter.jwt")
public class JwtSecretProperties {

    /** HMAC-SHA256 签名密钥，长度建议 >= 32 位随机串 */
    private String secret;

    @PostConstruct
    public void init() {
        JwtSecrets.init(secret);
    }
}
