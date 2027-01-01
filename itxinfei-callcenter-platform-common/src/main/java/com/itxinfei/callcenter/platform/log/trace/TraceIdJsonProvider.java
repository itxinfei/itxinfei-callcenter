package com.itxinfei.callcenter.platform.log.trace;

import cn.hutool.core.util.StrUtil;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.LoggerContextVO;
import com.itxinfei.callcenter.platform.util.Fc;
import net.logstash.logback.composite.AbstractFieldJsonProvider;
import net.logstash.logback.composite.FieldNamesAware;
import net.logstash.logback.composite.JsonWritingUtils;
import net.logstash.logback.fieldnames.LogstashFieldNames;
import tools.jackson.core.JsonGenerator;

/**
 * ELK 日志字段提供者：把 traceId 写入 JSON 日志。
 *
 * @author itxinfei（心飞为你飞）
 */
public class TraceIdJsonProvider extends AbstractFieldJsonProvider<ILoggingEvent>
        implements FieldNamesAware<LogstashFieldNames> {

    @Override
    public void writeTo(JsonGenerator generator, ILoggingEvent event) {
        String tracingId = getTracingId(event);
        tracingId = StrUtil.trim(tracingId);
        if (Fc.isBlank(tracingId) || StrUtil.equalsAnyIgnoreCase(tracingId, "N/A", "Ignored_Trace")) {
            tracingId = event.getMDCPropertyMap().get(TraceIdPatternConverter.TRACE_ID);
        }
        JsonWritingUtils.writeStringField(generator, getFieldName(), tracingId);
    }

    @Override
    public void setFieldNames(LogstashFieldNames fieldNames) {
        setFieldName(TraceIdPatternConverter.TRACE_ID);
    }

    public String getTracingId(ILoggingEvent event) {
        LoggerContextVO loggerContextVO = event.getLoggerContextVO();
        return loggerContextVO.getPropertyMap().get(TraceIdPatternConverter.TRACING_NAME);
    }
}
