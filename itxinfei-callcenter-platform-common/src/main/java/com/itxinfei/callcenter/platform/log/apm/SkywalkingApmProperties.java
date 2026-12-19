package com.itxinfei.callcenter.platform.log.apm;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * Skywalking APM 属性：开关与排除路径。
 *
 * @author itxinfei
 */
@Data
public class SkywalkingApmProperties {

    private boolean enable = true;

    private List<String> excludes = new ArrayList<>();
}
