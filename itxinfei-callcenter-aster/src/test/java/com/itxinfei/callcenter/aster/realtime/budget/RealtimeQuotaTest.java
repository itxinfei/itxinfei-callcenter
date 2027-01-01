package com.itxinfei.callcenter.aster.realtime.budget;

import com.itxinfei.callcenter.aster.realtime.model.RealtimeSessionConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 通话时长额度硬止损自检
 *
 * <p>
 * 盯的是真实契约，不是覆盖率：
 * <ol>
 *   <li>默认值必须保守（单通 300s、单日 1800s），否则"忘记挂机"会直接烧穿免费额度；</li>
 *   <li>后台 modelParams 能覆盖默认，且 0 表示真正关闭闸门（自建模型才这么用）；</li>
 *   <li>非法值必须回落默认，不能因为一个字符串把闸门变成"永久放行"；</li>
 *   <li>累计到上限后 {@code isExhausted} 必须为 true，不同智能体之间不串账。</li>
 * </ol>
 *
 * @author itxinfei（心飞为你飞）
 */
class RealtimeQuotaTest {

    private RealtimeQuotaManager manager;

    @BeforeEach
    void setUp() {
        manager = new RealtimeQuotaManager();
        manager.resetAll();
    }

    @Test
    void defaultsAreConservativeByDesign() {
        RealtimeSessionConfig config = new RealtimeSessionConfig();
        assertEquals(300L, config.maxCallSeconds(), "默认单通上限应为 300s");
        assertEquals(1800L, config.maxDailySeconds(), "默认单日上限应为 1800s");
        assertTrue(config.isCallLimitEnabled(), "默认必须开启单通闸门");
        assertEquals(RealtimeSessionConfig.DEFAULT_QUOTA_TEXT, config.quotaHangupText());
    }

    @Test
    void modelParamsOverrideDefaultsAndZeroDisables() {
        Map<String, Object> params = new HashMap<>();
        params.put("maxCallSeconds", 120);
        params.put("maxDailySeconds", "3600");
        params.put("quotaHangupText", "今天的体验额度用完了，明天再聊。");
        RealtimeSessionConfig config = new RealtimeSessionConfig().setModelParams(params);
        assertEquals(120L, config.maxCallSeconds());
        assertEquals(3600L, config.maxDailySeconds(), "字符串形式的数字也要认");
        assertEquals("今天的体验额度用完了，明天再聊。", config.quotaHangupText());

        Map<String, Object> disabled = new HashMap<>();
        disabled.put("maxCallSeconds", 0);
        disabled.put("maxDailySeconds", -1);
        RealtimeSessionConfig offConfig = new RealtimeSessionConfig().setModelParams(disabled);
        assertFalse(offConfig.isCallLimitEnabled(), "0 必须真的关闭单通闸门");
        assertEquals(0L, offConfig.maxCallSeconds());
        assertEquals(-1L, offConfig.maxDailySeconds());
    }

    @Test
    void illegalNumberFallsBackToDefaultNotToUnlimited() {
        Map<String, Object> params = new HashMap<>();
        params.put("maxCallSeconds", "abc");
        RealtimeSessionConfig config = new RealtimeSessionConfig().setModelParams(params);
        assertEquals(RealtimeSessionConfig.DEFAULT_MAX_CALL_SECONDS, config.maxCallSeconds(),
                "非法值必须回落默认，绝不能变成不限");
        assertTrue(config.isCallLimitEnabled());
    }

    @Test
    void exhaustedOnlyAfterAccumulationReachesLimit() {
        long agentId = 1001L;
        long limit = 1800L;
        assertFalse(manager.isExhausted(agentId, limit), "初始应为可用");
        manager.addSeconds(agentId, 1700L);
        assertFalse(manager.isExhausted(agentId, limit), "1700/1800 仍可接");
        assertEquals(100L, manager.remainingSeconds(agentId, limit));

        manager.addSeconds(agentId, 100L);
        assertEquals(1800L, manager.usedToday(agentId));
        assertTrue(manager.isExhausted(agentId, limit), "刚好到上限即应拒接");
        assertEquals(0L, manager.remainingSeconds(agentId, limit), "剩余不允许为负");
    }

    @Test
    void unlimitedDailyNeverBlocks() {
        long agentId = 1002L;
        manager.addSeconds(agentId, 9999L);
        assertFalse(manager.isExhausted(agentId, 0L), "0 代表不限，必须永远放行");
        assertEquals(Long.MAX_VALUE, manager.remainingSeconds(agentId, 0L));
    }

    @Test
    void agentsAreIsolatedAndNonPositiveIgnored() {
        manager.addSeconds(2001L, 1800L);
        assertTrue(manager.isExhausted(2001L, 1800L));
        assertFalse(manager.isExhausted(2002L, 1800L), "别的智能体不应被串账");

        long before = manager.usedToday(2002L);
        manager.addSeconds(2002L, 0L);
        manager.addSeconds(2002L, -50L);
        assertEquals(before, manager.usedToday(2002L), "0 与负数不得计数");
    }

    @Test
    void tokenEstimateIsRoughButMonotonic() {
        assertEquals(0L, manager.estimateTokens(0L));
        assertEquals(25L * 60L, manager.estimateTokens(60L), "60s 按 25 token/s 粗估为 1500");
        assertTrue(manager.estimateTokens(120L) > manager.estimateTokens(60L));
    }

    @Test
    void modelLevelValueWinsOverAgentParams() {
        Map<String, Object> params = new HashMap<>();
        params.put("maxCallSeconds", 600);
        params.put("maxDailySeconds", 7200);
        RealtimeSessionConfig config = new RealtimeSessionConfig()
                .setModelParams(params)
                .setModelMaxCallSeconds(180)
                .setModelMaxDailySeconds(900);
        assertEquals(180L, config.maxCallSeconds(), "模型配置页填了就以模型为准");
        assertEquals(900L, config.maxDailySeconds());
    }

    @Test
    void modelLevelNullFallsBackToAgentParamsThenDefault() {
        Map<String, Object> params = new HashMap<>();
        params.put("maxCallSeconds", 600);
        RealtimeSessionConfig fromAgent = new RealtimeSessionConfig()
                .setModelParams(params)
                .setModelMaxCallSeconds(null);
        assertEquals(600L, fromAgent.maxCallSeconds(), "模型没填时回落到智能体参数");

        RealtimeSessionConfig fromDefault = new RealtimeSessionConfig()
                .setModelParams(new HashMap<>())
                .setModelMaxCallSeconds(null);
        assertEquals(RealtimeSessionConfig.DEFAULT_MAX_CALL_SECONDS, fromDefault.maxCallSeconds());
        assertEquals(1800L, fromDefault.maxDailySeconds());
    }

    /** 假存储：模拟"库里已经有历史用量"，等同一次重启后的开机现场 */
    private static final class FakeStore implements RealtimeUsageStore {
        private final Map<Long, Long> persisted = new HashMap<>();

        private void seed(long agentId, long seconds) {
            persisted.put(agentId, seconds);
        }

        private long written(long agentId) {
            return persisted.getOrDefault(agentId, 0L);
        }

        @Override
        public long secondsOf(Long agentId, LocalDate date) {
            return persisted.getOrDefault(agentId == null ? 0L : agentId, 0L);
        }

        @Override
        public void addSeconds(Long agentId, LocalDate date, long seconds) {
            persisted.merge(agentId == null ? 0L : agentId, seconds, Long::sum);
        }
    }

    @Test
    void restartedProcessPicksUpPersistedUsage() {
        FakeStore store = new FakeStore();
        store.seed(3001L, 1700L);
        RealtimeQuotaManager afterRestart = new RealtimeQuotaManager(store);

        assertEquals(1700L, afterRestart.usedToday(3001L), "重启后首次判定必须接上库里的历史，而不是从 0 起算");
        assertEquals(100L, afterRestart.remainingSeconds(3001L, 1800L));
        assertFalse(afterRestart.isExhausted(3001L, 1800L), "1700/1800 仍可接");

        afterRestart.addSeconds(3001L, 100L);
        assertTrue(afterRestart.isExhausted(3001L, 1800L), "补上 100s 后应精确触顶");
        assertEquals(1800L, store.written(3001L), "挂机上报要落到存储，下次重启才能接着算");
    }

    @Test
    void resetOnlyClearsMemoryThenReloadsBaselineFromStore() {
        FakeStore store = new FakeStore();
        store.seed(4001L, 900L);
        RealtimeQuotaManager fresh = new RealtimeQuotaManager(store);

        assertEquals(900L, fresh.usedToday(4001L));
        fresh.resetAll();
        assertEquals(900L, fresh.usedToday(4001L), "resetAll 只清内存，下次判定重新从存储载入基线");
    }
}
