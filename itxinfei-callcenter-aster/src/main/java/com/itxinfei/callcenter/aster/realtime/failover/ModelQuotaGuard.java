package com.itxinfei.callcenter.aster.realtime.failover;

import cn.hutool.core.util.StrUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 模型「额度耗尽」守卫
 *
 * <p>解决免费额度的两个现实问题：</p>
 * <ol>
 *   <li>平台没有公开的余额查询接口，只能靠调用返回的错误识别"额度用尽/欠费"。官方错误码口径：
 *       {@code 429 + Throttling.AllocationQuota / insufficient_quota}（限流或额度不足）、
 *       {@code 403 + Arrearage}（欠费停服），见百炼《错误码》文档。</li>
 *   <li>命中后立即在该进程内把该型号标记为不可用；下一次建会话时由
 *       {@link #pickCandidate(Modal, String)} 从候选顺序里挑下一个仍有额度的同模态型号，
 *       不打断正在进行的通话。</li>
 * </ol>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ModelQuotaGuard {

    /** 模型模态 */
    public enum Modal {
        ASR, TTS, CHAT, REALTIME
    }

    private static final String[] QUOTA_ERROR_MARKERS = {
            "Throttling.AllocationQuota",
            "insufficient_quota",
            "InsufficientBalance",
            "insufficient balance",
            "Arrearage",
            "arrears",
            "QuotaExceeded",
            "quota exceeded",
            "out_of_credit"
    };

    private final ModelFailoverProperties properties;

    /** model -> 标记到期时间戳（ms） */
    private final ConcurrentHashMap<String, Long> exhaustedAt = new ConcurrentHashMap<>();

    /**
     * 判断异常链/文本是否为额度类错误。
     * <br/>只按平台公布的额度/欠费错误码匹配，不泛化到普通限流（避免把瞬时 429 当成永久耗尽）。
     */
    public boolean isQuotaError(Throwable throwable) {
        if (throwable == null) {
            return false;
        }
        Throwable current = throwable;
        // 循环上限 8 层，防自引用异常链
        for (int i = 0; i < 8 && current != null; i++) {
            if (isQuotaMessage(current.getMessage()) || isQuotaMessage(current.getClass().getSimpleName())) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    /** 服务端以文本形式推回的异常事件（如 ASR WebSocket 错误帧、网关错误消息体） */
    public boolean isQuotaMessage(String message) {
        if (StrUtil.isBlank(message)) {
            return false;
        }
        String lower = message.toLowerCase();
        for (String marker : QUOTA_ERROR_MARKERS) {
            if (lower.contains(marker.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    /** 命中额度类错误时标记该模型；返回是否首次标记 */
    public boolean markExhaustedIfNeeded(String model, Throwable throwable) {
        if (!properties.isEnabled() || StrUtil.isBlank(model) || !isQuotaError(throwable)) {
            return false;
        }
        return markExhausted(model);
    }

    /** 服务端文本形式错误（无异常对象） */
    public boolean markExhaustedIfNeeded(String model, String errorMessage) {
        if (!properties.isEnabled() || StrUtil.isBlank(model) || !isQuotaMessage(errorMessage)) {
            return false;
        }
        return markExhausted(model);
    }

    /** 标记某型号额度耗尽；返回 true 表示本次是首次标记（用于打告警日志） */
    public boolean markExhausted(String model) {
        if (StrUtil.isBlank(model)) {
            return false;
        }
        Long previous = exhaustedAt.put(model, System.currentTimeMillis() + properties.getTtlHours() * 3600_000L);
        if (previous == null) {
            log.warn("[ModelQuota] 模型额度耗尽，已临时停用 {} 小时，后续会话将跳过: model={}",
                    properties.getTtlHours(), model);
        }
        return previous == null;
    }

    /** 手工解除标记（后台发现额度恢复时可用） */
    public void clear(String model) {
        if (StrUtil.isNotBlank(model)) {
            exhaustedAt.remove(model);
        }
    }

    /** 该型号当前是否被标记为额度耗尽 */
    public boolean isExhausted(String model) {
        if (StrUtil.isBlank(model)) {
            return false;
        }
        Long expireAt = exhaustedAt.get(model);
        if (expireAt == null) {
            return false;
        }
        if (expireAt <= System.currentTimeMillis()) {
            exhaustedAt.remove(model);
            return false;
        }
        return true;
    }

    /**
     * 从候选顺序里挑下一个未耗尽的型号。
     *
     * @param modal   模态
     * @param current 当前使用的型号
     * @return 候选中第一个可用型号；当前型号可用时原样返回；无可用候选时返回当前型号（由调用方决定兜底）
     */
    public String pickCandidate(Modal modal, String current) {
        List<String> candidates = candidatesOf(modal);
        if (candidates.isEmpty()) {
            return current;
        }
        // 首选本身没被标记就继续用它
        if (!isExhausted(current)) {
            return current;
        }
        for (String candidate : candidates) {
            if (StrUtil.isBlank(candidate)) {
                continue;
            }
            if (candidate.equals(current)) {
                continue;
            }
            if (!isExhausted(candidate)) {
                log.warn("[ModelQuota] 默认模型额度耗尽，切换到备用模型: {} -> {}", current, candidate);
                return candidate;
            }
        }
        return current;
    }

    private List<String> candidatesOf(Modal modal) {
        if (modal == null) {
            return List.of();
        }
        switch (modal) {
            case ASR:
                return properties.getAsr();
            case TTS:
                return properties.getTts();
            case CHAT:
                return properties.getChat();
            case REALTIME:
                return properties.getRealtime();
            default:
                return List.of();
        }
    }
}
