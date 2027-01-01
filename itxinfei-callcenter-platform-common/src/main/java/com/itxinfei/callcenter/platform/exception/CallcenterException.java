package com.itxinfei.callcenter.platform.exception;


import com.itxinfei.callcenter.platform.exception.CallcenterError;

/**
 * @author itxinfei（心飞为你飞）
 */
public class CallcenterException extends RuntimeException {
    private int code;

    public CallcenterException(String message) {
        super(message);
    }

    public CallcenterException(int code, String message) {
        super(message);
        this.code = code;
    }

    public CallcenterException(CallcenterError err) {
        super(err.getMessage());
        this.code = err.getCode();
    }

    public CallcenterException(Throwable cause) {
        super(cause);
    }

    public CallcenterException(CallcenterError err, Throwable cause) {
        super(err.getMessage(), cause);
        this.code = err.getCode();
    }

    public int getCode() {
        return code;
    }

    @Override
    public String getMessage() {
        return super.getMessage();
    }


}

