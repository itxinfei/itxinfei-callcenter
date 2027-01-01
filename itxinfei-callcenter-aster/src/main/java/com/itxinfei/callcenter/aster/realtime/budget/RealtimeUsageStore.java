package com.itxinfei.callcenter.aster.realtime.budget;

import java.time.LocalDate;

/**
 * 额度用量存储（把"今天用了多少秒"从纯内存挪到可持久化的位置）
 * <br/>
 * 抽成接口是为了两件事：单测能塞一个假实现，不碰数据库；
 * 数据库不可用时 {@link RealtimeQuotaManager} 能退化回纯内存，不至于把通话链路带崩。
 *
 * @author itxinfei（心飞为你飞）
 */
public interface RealtimeUsageStore {

    /**
     * 读取某智能体某日已累计的秒数
     *
     * @param agentId 智能体ID
     * @param date    自然日
     * @return 已累计秒数，无记录返回 0
     */
    long secondsOf(Long agentId, LocalDate date);

    /**
     * 累加某智能体某日的用量
     *
     * @param agentId 智能体ID
     * @param date    自然日
     * @param seconds 本次新增秒数
     */
    void addSeconds(Long agentId, LocalDate date, long seconds);

    /**
     * 累加某智能体某日的 token 用量与成本（模型侧上报才调用，拿不到用量就不报）
     *
     * @param agentId          智能体ID
     * @param date             自然日
     * @param promptTokens     本次新增输入 token
     * @param completionTokens 本次新增输出 token
     * @param cost             本次新增成本（元），单价未配时为 0
     */
    default void addTokens(Long agentId, LocalDate date, long promptTokens, long completionTokens,
                           java.math.BigDecimal cost) {
        // 默认不落库：秒数才是额度闸门的依据，token 只用于成本统计
    }

    /** 空实现：不读不写，行为等同纯内存计数（单测与降级用） */
    RealtimeUsageStore MEMORY = new RealtimeUsageStore() {
        @Override
        public long secondsOf(Long agentId, LocalDate date) {
            return 0L;
        }

        @Override
        public void addSeconds(Long agentId, LocalDate date, long seconds) {
            // 不落库
        }
    };
}
