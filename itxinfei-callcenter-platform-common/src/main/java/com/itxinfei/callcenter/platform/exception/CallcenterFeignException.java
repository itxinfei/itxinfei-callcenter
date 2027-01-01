package com.itxinfei.callcenter.platform.exception;

/**
 * @author itxinfei（心飞为你飞）
 * @date 2024/3/6 21:10
 * @description
 */
public class CallcenterFeignException extends RuntimeException{

    private int code;

    public CallcenterFeignException(String message) {
        super(message);
    }

    public CallcenterFeignException(int code, String message) {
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

