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
 * @author itxinfei（心飞为你飞）
 */
public final class AsteriskChannelName {

    private AsteriskChannelName() {
    }

    /**
     * 机器人外呼被叫腿的 Local 通道名前缀，形如
     * {@code Local/dial-<callId>-<超时秒>-<端点>-<被叫号码>@outbound-robot-dial-0000002d;1}。
     */
    private static final String ROBOT_DIAL_PREFIX = "dial-";

    /**
     * 按列宽截断通道名。
     * <p>
     * 机器人外呼的 Local 通道名可到 90 字符以上（{@code Local/dial-<callId>-<超时>-<端点>-<号码>@context-0000004d;1}），
     * 原列宽 {@code varchar(50)} 直接抛 {@code Data too long for column 'channel_name'}，整条话单写不进去，
     * 表现为后台通话记录一条都没有。这里兜底截断，避免一条通道名把整通话单拖死。
     *
     * @param channel Asterisk 通道名，可为 null
     * @param max     列宽上限
     * @return 截断后的通道名
     */
    public static String limit(String channel, int max) {
        if (channel == null) {
            return null;
        }
        return channel.length() <= max ? channel : channel.substring(0, max);
    }

    /**
     * 反解端点名/分机号：取 {@code /} 之后、最后一个 {@code -} 之前的部分。
     * <p>
     * 机器人外呼的被叫腿是 {@code Local/dial-<callId>-<超时>-<端点>-<号码>@context} 这种形态（见
     * {@code PjsipOutboundDialPlan#buildRobotChannel}），端点不在末尾，这里按段位单独取；
     * 否则 AGI 认不出端点，整条外呼会在「呼入端点不存在或缺少租户配置」处中断，话单和录音都写不出来。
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
        if (name.startsWith(ROBOT_DIAL_PREFIX)) {
            // 去掉 "dial-" 后是 <callId>-<超时>-<端点>-<号码>@context，端点固定在第 3 段（下标 2）
            String body = name.substring(ROBOT_DIAL_PREFIX.length());
            String[] parts = body.split("-", 4);
            return parts.length >= 3 && StrUtil.isNotBlank(parts[2]) ? parts[2].trim() : null;
        }
        return StrUtil.isBlank(name) ? null : name.trim();
    }
}
