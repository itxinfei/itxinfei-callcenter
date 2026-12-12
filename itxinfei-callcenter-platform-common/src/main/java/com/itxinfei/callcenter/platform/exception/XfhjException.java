package com.itxinfei.callcenter.platform.exception;


import com.itxinfei.callcenter.platform.exception.XfhjError;

/**
 * @author mr.gmac
 */
public class XfhjException extends RuntimeException {
    private int code;

    public XfhjException(String message) {
        super(message);
    }

    public XfhjException(int code, String message) {
        super(message);
        this.code = code;
    }

    public XfhjException(XfhjError err) {
        super(err.getMessage());
        this.code = err.getCode();
    }

    public XfhjException(Throwable cause) {
        super(cause);
    }

    public XfhjException(XfhjError err, Throwable cause) {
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

