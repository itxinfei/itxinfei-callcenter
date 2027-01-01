package com.itxinfei.callcenter.platform.log.trace;

import cn.hutool.core.util.StrUtil;
import org.apache.skywalking.apm.toolkit.log.logback.v1.x.LogbackPatternConverter;
import org.slf4j.MDC;

/**
 * traceId 日志转换器：优先取 Skywalking TID，缺失时回落 MDC，并回写 MDC 供后续输出使用。
 *
 * @author itxinfei（心飞为你飞）
 */
public class TraceIdPatternConverter extends LogbackPatternConverter {

    public static final String TRACING_NAME = "TID";
    public static final String TRACING_NONE = "N/A";
    public static final String TRACING_IGNORE = "Ignored_Trace";
    public static final String TRACE_ID = "traceId";
    public static final String SPAN_ID = "spanId";

    public TraceIdPatternConverter() {
    }

    @Override
    public String convert(ch.qos.logback.classic.spi.ILoggingEvent event) {
        String traceId = super.convert(event);
        traceId = StrUtil.removePrefix(traceId, TRACING_NAME + ":");
        traceId = StrUtil.trim(traceId);
        if (StrUtil.isBlank(traceId) || StrUtil.equalsAnyIgnoreCase(traceId, TRACING_NONE, TRACING_IGNORE)) {
            traceId = MDC.get(TRACE_ID);
        }
        MDC.put(TRACE_ID, traceId);
        return StrUtil.blankToDefault(traceId, "");
    }
}
