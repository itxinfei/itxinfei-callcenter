package com.itxinfei.callcenter.platform.auth.utils;

import com.itxinfei.callcenter.platform.auth.exception.PlatformAuthException;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 客户端凭据解析：正常形态、大小写前缀、密钥含冒号、非法输入四个面。
 */
class ClientAuthenticatorTest {

    private static String basic(String plain) {
        return "Basic " + Base64.getEncoder().encodeToString(plain.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void parsesClientCodeAndSecret() {
        assertArrayEquals(new String[]{"itxinfei-callcenter-web", "s3cr3t"}, ClientAuthenticator.parse(basic("itxinfei-callcenter-web:s3cr3t")));
        assertEquals("itxinfei-callcenter-web", ClientAuthenticator.clientCode(basic("itxinfei-callcenter-web:s3cr3t")));
    }

    @Test
    void acceptsLowercasePrefix() {
        String header = "basic " + Base64.getEncoder().encodeToString("app:key".getBytes(StandardCharsets.UTF_8));
        assertEquals("app", ClientAuthenticator.parse(header)[0]);
    }

    @Test
    void keepsColonInsideSecret() {
        assertArrayEquals(new String[]{"app", "a:b:c"}, ClientAuthenticator.parse(basic("app:a:b:c")));
    }

    @Test
    void rejectsMissingOrBrokenHeader() {
        assertThrows(PlatformAuthException.class, () -> ClientAuthenticator.parse(null));
        assertThrows(PlatformAuthException.class, () -> ClientAuthenticator.parse("Bearer token"));
        assertThrows(PlatformAuthException.class, () -> ClientAuthenticator.parse("Basic not-base64!!"));
        assertThrows(PlatformAuthException.class, () -> ClientAuthenticator.parse(basic("noseparator")));
    }
}
