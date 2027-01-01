package com.itxinfei.callcenter.platform.exception.vo;


/**
 * 错误信息返回实体
 *
 * @author itxinfei（心飞为你飞）
 */
public class ErrorReturnJson {

    private int code = -1;
    private boolean status = false;
    private String message = "请求失败";
    /**
     * 排查关联键：系统异常时由服务端生成，与本次请求的日志、错误记录对应；
     * 前端/调用方上报该值即可定位完整堆栈，无需也不应看到原始异常消息。
     */
    private String traceId;
    private Object data;

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public boolean isStatus() {
        return status;
    }

    public void setStatus(boolean status) {
        this.status = status;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getTraceId() {
        return traceId;
    }

    public void setTraceId(String traceId) {
        this.traceId = traceId;
    }

    public Object getData() {
        return data;
    }

    public void setData(Object data) {
        this.data = data;
    }
}

