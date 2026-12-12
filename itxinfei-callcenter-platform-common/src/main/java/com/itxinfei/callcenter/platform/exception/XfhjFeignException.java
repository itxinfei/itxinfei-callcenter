package com.itxinfei.callcenter.platform.exception;

/**
 * @author mr.g
 * @date 2024/3/6 21:10
 * @description
 */
public class XfhjFeignException extends RuntimeException{

    private int code;

    public XfhjFeignException(String message) {
        super(message);
    }

    public XfhjFeignException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }

    @Override
    public String getMessage() {
        return super.getMessage();
    }

}

