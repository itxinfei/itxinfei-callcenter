package com.itxinfei.callcenter.platform.log.trace;

import org.apache.skywalking.apm.toolkit.log.logback.v1.x.TraceIdPatternLogbackLayout;

/**
 * 日志布局：在 Skywalking 默认 pattern 转换器上注册 traceId，使 %traceId 可用。
 *
 * @author itxinfei（心飞为你飞）
 */
public class TraceIdLayout extends TraceIdPatternLogbackLayout {

    static {
        defaultConverterMap.put("traceId", TraceIdPatternConverter.class.getName());
    }
}
