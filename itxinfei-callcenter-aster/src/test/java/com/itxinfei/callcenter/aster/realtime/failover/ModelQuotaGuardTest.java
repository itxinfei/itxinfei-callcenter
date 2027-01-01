package com.itxinfei.callcenter.aster.realtime.failover;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 免费额度守卫行为锁死：只认平台公布的额度/欠费错误码，命中即停并切备用型号。
 *
 * @author itxinfei（心飞为你飞）
 */
class ModelQuotaGuardTest {

    private ModelFailoverProperties properties;
    private ModelQuotaGuard guard;

    @BeforeEach
    void setUp() {
        properties = new ModelFailoverProperties();
        properties.setEnabled(true);
        properties.setTtlHours(24);
        properties.setAsr(List.of("qwen-audio-3.1-asr-flash-streaming", "qwen-audio-3.1-asr-flash"));
        properties.setTts(List.of("qwen-audio-3.1-tts-flash", "qwen-audio-3.1-tts-next"));
        guard = new ModelQuotaGuard(properties);
    }

    @Test
    void recognizesOfficialQuotaErrorCodes() {
        assertTrue(guard.isQuotaMessage("Throttling.AllocationQuota: free quota exhausted"));
        assertTrue(guard.isQuotaMessage("insufficient_quota"));
        assertTrue(guard.isQuotaMessage("{\"code\":\"Arrearage\",\"message\":\"account arrears\"}"));
        assertTrue(guard.isQuotaError(new RuntimeException(
                new IllegalStateException("dashscope call failed: InsufficientBalance"))));
    }

    /** 普通限流不是额度耗尽，不能误判成永久停用 */
    @Test
    void doesNotTreatPlainRateLimitAsExhausted() {
        assertFalse(guard.isQuotaMessage("Throttling.RateQuota: too many requests"));
        assertFalse(guard.isQuotaMessage("connection timeout"));
        assertFalse(guard.isQuotaError(null));
    }

    @Test
    void marksModelExhaustedOnQuotaError() {
        String model = "qwen-audio-3.1-asr-flash-streaming";
        assertFalse(guard.isExhausted(model));

        boolean first = guard.markExhaustedIfNeeded(model, new RuntimeException("insufficient_quota"));
        assertTrue(first);
        assertTrue(guard.isExhausted(model));
        // 重复标记不再算首次
        assertFalse(guard.markExhaustedIfNeeded(model, new RuntimeException("insufficient_quota")));
    }

    @Test
    void picksNextCandidateWhenPreferredExhausted() {
        String preferred = "qwen-audio-3.1-asr-flash-streaming";
        // 首选健康：原样返回
        assertEquals(preferred, guard.pickCandidate(ModelQuotaGuard.Modal.ASR, preferred));

        guard.markExhausted(preferred);
        assertEquals("qwen-audio-3.1-asr-flash",
                guard.pickCandidate(ModelQuotaGuard.Modal.ASR, preferred));

        // 候选全耗尽：退回当前型号，由上层报错而不是静默换到不相干模型
        guard.markExhausted("qwen-audio-3.1-asr-flash");
        assertEquals(preferred, guard.pickCandidate(ModelQuotaGuard.Modal.ASR, preferred));
    }

    @Test
    void ttlExpiresAndRecovers() throws InterruptedException {
        properties.setTtlHours(0);
        String model = "qwen-audio-3.1-tts-flash";
        guard.markExhausted(model);
        // ttl=0 表示立即过期，下一次判定即恢复
        assertFalse(guard.isExhausted(model));
    }

    @Test
    void disabledGuardNeverMarks() {
        properties.setEnabled(false);
        assertFalse(guard.markExhaustedIfNeeded("qwen-audio-3.1-tts-flash", new RuntimeException("insufficient_quota")));
        assertFalse(guard.isExhausted("qwen-audio-3.1-tts-flash"));
    }
}
