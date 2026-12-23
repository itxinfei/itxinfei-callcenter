package com.itxinfei.callcenter.platform.exception.listener;

import org.springframework.context.ApplicationEvent;
import com.itxinfei.callcenter.platform.exception.model.ErrorLogDTO;

/**
 * 异步监听操作日志
 *
 * @Author 心飞为你飞
 * @Date 2021/5/1 0001 1:01
 */
public class ErrorLogEvent extends ApplicationEvent {

    private static final long serialVersionUID = 2989466062036390477L;

    /**
     * Create a new {@code ApplicationEvent}.
     */
    public ErrorLogEvent(ErrorLogDTO log) {
        super(log);
    }
}

