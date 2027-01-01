package com.itxinfei.callcenter.aster.constants;

/**
 * Asterisk 中继端点标识规则。
 * <p>
 * 中继端点统一为 {@code trunk_<正整数ID>}。这条规则同时被实体、下发器、外呼调度、路由和
 * 呼入守卫使用，不能在各处各写一套 startsWith/substring，否则 {@code trunk_01}、
 * {@code trunk_0} 这类值会出现一处接受、另一处拒绝。
 *
 * @author itxinfei（心飞为你飞）
 */
public final class TrunkEndpoint {

    public static final String PREFIX = "trunk_";

    private TrunkEndpoint() {
    }

    /**
     * 按中继ID生成端点标识；ID为空或非正数时返回 null。
     */
    public static String of(Long trunkId) {
        return trunkId == null || trunkId <= 0 ? null : PREFIX + trunkId;
    }

    /**
     * 是否是合法的中继端点标识；{@code trunk_} 后的数字必须是能被 Long 承载的正整数。
     */
    public static boolean isValid(String endpoint) {
        return parse(endpoint) != null;
    }

    /**
     * 解析中继ID；非法标识返回 null，不抛异常。
     */
    public static Long parse(String endpoint) {
        if (endpoint == null || !endpoint.startsWith(PREFIX)) {
            return null;
        }
        return PositiveId.parse(endpoint.substring(PREFIX.length()));
    }
}
