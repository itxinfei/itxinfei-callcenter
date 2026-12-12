package com.itxinfei.callcenter.platform.auth.exception;

/**
 * 认证与权限异常：替代 jpower 的 CallcenterException 在 auth 场景中的用法。
 */
public class PlatformAuthException extends RuntimeException {

    private final int code;

    public PlatformAuthException(String message) {
        this(401, message);
    }

    public PlatformAuthException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }
}
