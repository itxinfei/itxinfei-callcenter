package com.itxinfei.callcenter.platform.auth.exception;

/**
 * 认证与权限异常：用于 auth 场景的异常类型。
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
