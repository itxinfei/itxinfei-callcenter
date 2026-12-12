package com.itxinfei.callcenter.platform.auth.utils;

import com.itxinfei.callcenter.platform.auth.exception.PlatformAuthException;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * 客户端凭据解析：替代 jpower ShieldUtil 的 getClientInfo / extractClient。
 * 只负责把 Authorization 头解成 clientCode + clientSecret，是否合法由调用方用 ClientDTO 校验。
 */
public class ClientAuthenticator {

    private static final String BASIC_PREFIX = "Basic ";
    private static final String BASIC_PREFIX_EXT = "basic ";

    private ClientAuthenticator() {
    }

    /**
     * @param authorizationHeader Authorization 头原值，形如 "Basic base64(clientCode:clientSecret)"
     * @return [clientCode, clientSecret]
     */
    public static String[] parse(String authorizationHeader) {
        if (authorizationHeader == null || authorizationHeader.isBlank()) {
            throw new PlatformAuthException(401, "请求头中没有客户端信息");
        }
        String header = authorizationHeader.replace(BASIC_PREFIX_EXT, BASIC_PREFIX);
        if (!header.startsWith(BASIC_PREFIX)) {
            throw new PlatformAuthException(401, "请求头中没有客户端信息");
        }
        return extractClient(header.substring(BASIC_PREFIX.length()).trim());
    }

    /**
     * 解 base64 并拆出客户端编码与密钥。
     */
    public static String[] extractClient(String decodeBasic) {
        String decoded;
        try {
            decoded = new String(Base64.getDecoder().decode(decodeBasic), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            throw new PlatformAuthException(401, "无效的基本身份验证令牌");
        }
        int separator = decoded.indexOf(':');
        if (separator <= 0 || separator == decoded.length() - 1) {
            throw new PlatformAuthException(401, "无效的基本身份验证令牌");
        }
        return new String[]{decoded.substring(0, separator), decoded.substring(separator + 1)};
    }

    /**
     * 密钥里允许出现冒号，按第一个冒号切分之外的内容全部归密钥。
     */
    public static String clientCode(String authorizationHeader) {
        return parse(authorizationHeader)[0];
    }
}
