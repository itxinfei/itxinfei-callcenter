package com.itxinfei.callcenter.aster.service.line;

import java.util.Locale;
import java.util.Set;

/**
 * 线路测试类型。
 * <p>
 * 测试入口只允许这三类，避免 {@code real-call} 之类未知值被某个适配器当成成功。
 * 归一化只做 trim + lower，不把未知值猜成 connectivity。
 *
 * @author itxinfei（心飞为你飞）
 */
public final class LineTestMode {

    public static final String CONNECTIVITY = "connectivity";
    public static final String INBOUND = "inbound";
    public static final String OUTBOUND = "outbound";
    public static final String UNSUPPORTED_MESSAGE = "测试类型只支持 connectivity、inbound、outbound";

    private static final Set<String> SUPPORTED = Set.of(CONNECTIVITY, INBOUND, OUTBOUND);

    private LineTestMode() {
    }

    public static String normalize(String mode) {
        return mode == null || mode.isBlank() ? CONNECTIVITY : mode.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean supports(String mode) {
        return mode != null && SUPPORTED.contains(mode);
    }
}
