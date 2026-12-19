package com.itxinfei.callcenter.aster.utils;

import cn.hutool.core.util.StrUtil;

/**
 * Asterisk 通道名反解工具（唯一口径）。
 * <p>
 * 通道名形态为 {@code 技术/端点名-序号}，例如 {@code PJSIP/3001-0000002d}、
 * {@code PJSIP/trunk_115099999999999901-0000002c}。端点名自身可能含连字符
 * （{@code sim-carrier}、{@code t000001_3001} 之外的租户前缀写法等），
 * 因此必须按<b>最后一个</b> {@code -} 切分，才能拿到完整端点名/分机号。
 * <p>
 * 历史实现用 {@code StrUtil.subBetween(channel, "/", "-")}（第一个 {@code -}），
 * 会把 {@code PJSIP/sim-carrier-00000001} 截成 {@code sim}，导致端点查不到、
 * 呼入被 {@code DID_TRUNK_MISMATCH} 拒绝（2026-11-29 实测）。
 * 新增任何"从通道名取端点"的逻辑一律走这里，不要再散着写 subBetween。
 *
 * @author itxinfei
 */
public final class AsteriskChannelName {

    private AsteriskChannelName() {
    }

    /**
     * 反解端点名/分机号：取 {@code /} 之后、最后一个 {@code -} 之前的部分。
     *
     * @param channel Asterisk 通道名，可为 null
     * @return 端点名；入参为空、无 {@code /} 或端点段为空时返回 null
     */
    public static String endpointOf(String channel) {
        if (StrUtil.isBlank(channel)) {
            return null;
        }
        int slash = channel.indexOf('/');
        if (slash < 0) {
            return null;
        }
        int dash = channel.lastIndexOf('-');
        String name = dash > slash ? channel.substring(slash + 1, dash) : channel.substring(slash + 1);
        return StrUtil.isBlank(name) ? null : name.trim();
    }
}
