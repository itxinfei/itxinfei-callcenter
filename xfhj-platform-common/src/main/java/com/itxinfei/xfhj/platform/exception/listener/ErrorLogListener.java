package com.itxinfei.xfhj.platform.exception.listener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import com.itxinfei.xfhj.platform.deploy.property.XfhjProperties;
import com.itxinfei.xfhj.platform.exception.client.LogClient;
import com.itxinfei.xfhj.platform.exception.model.ErrorLogDTO;
import com.itxinfei.xfhj.platform.exception.utils.FieldCompletionUtil;
import com.itxinfei.xfhj.platform.util.Fc;

/**
 * 异步监听操作日志
 *
 * @author mr.g
 * @date 2021/5/1 0001 1:01
 */
@Slf4j
@RequiredArgsConstructor
public class ErrorLogListener {

    private final XfhjProperties properties;
    private final LogClient logClient;

    @Async
    @EventListener(ErrorLogEvent.class)
    public void saveApiLog(ErrorLogEvent event) {
        ErrorLogDTO errorLog = (ErrorLogDTO) event.getSource();
        FieldCompletionUtil.serverInfo(errorLog,properties);
        if (Fc.notNull(logClient)){
            logClient.saveErrorLog(errorLog);
        } else {
            log.warn("未发现LogClient实现类，无法处理错误日志，请继承LogClient进行实现...");
        }
    }

}

