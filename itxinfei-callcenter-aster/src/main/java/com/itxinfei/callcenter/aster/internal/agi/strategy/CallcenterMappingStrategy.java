package com.itxinfei.callcenter.aster.internal.agi.strategy;

import cn.hutool.core.map.MapUtil;
import org.asteriskjava.fastagi.AgiChannel;
import org.asteriskjava.fastagi.AgiRequest;
import org.asteriskjava.fastagi.AgiScript;
import org.asteriskjava.fastagi.MappingStrategy;

import java.util.Map;

public class CallcenterMappingStrategy implements MappingStrategy {
    private final Map<String, AgiScript> mappings;

    public CallcenterMappingStrategy(Map<String, AgiScript> mappings) {
        this.mappings = mappings;
    }

    private String getKey(String script){
        if (script == null) {
            return null;
        }
        // 归一化顺序：先去查询参数，再取 URL 末段（兼容 "/call.agi?type=1"、"/call.agi"、"call.agi"），
        // trim 同时清掉 Windows/CRLF 场景残留在行尾的 "\r"
        String normalized = script.trim();
        int query = normalized.indexOf('?');
        if (query >= 0) {
            normalized = normalized.substring(0, query);
        }
        int slash = normalized.lastIndexOf('/');
        if (slash >= 0) {
            normalized = normalized.substring(slash + 1);
        }
        return normalized;
    }

    @Override
    public AgiScript determineScript(AgiRequest request, AgiChannel channel) {
        if (MapUtil.isEmpty(mappings)) {
            return null;
        }

        AgiScript script = mappings.get(request.getScript());
        if (script == null){
            return mappings.get(getKey(request.getScript()));
        }
        return script;
    }
}

