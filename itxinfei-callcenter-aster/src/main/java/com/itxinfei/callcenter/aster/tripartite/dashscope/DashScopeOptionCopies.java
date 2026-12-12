package com.itxinfei.callcenter.aster.tripartite.dashscope;

import cn.hutool.core.bean.copier.CopyOptions;
import com.itxinfei.callcenter.platform.util.StringUtil;

/**
 * DashScope 配置合并的拷贝口径。
 * <p>ASR/TTS 两个客户端的「Bean 值 + 页面动态覆盖值」合并规则完全一致：忽略 null，
 * 且字符串只允许非空白值覆盖，空串不覆盖默认配置。集中一处定义，避免两份复制漂移。</p>
 */
public final class DashScopeOptionCopies {

    /** 忽略 null 与纯空白字符串的拷贝选项 */
    public static final CopyOptions IGNORE_BLANK_STRING = CopyOptions.create()
            .ignoreNullValue()
            .setPropertiesFilter((field, value) -> !(value instanceof String) || StringUtil.isNotBlank((String) value));

    private DashScopeOptionCopies() {
    }
}
