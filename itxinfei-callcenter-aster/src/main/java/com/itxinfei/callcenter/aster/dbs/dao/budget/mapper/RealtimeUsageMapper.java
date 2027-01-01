package com.itxinfei.callcenter.aster.dbs.dao.budget.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 实时通话额度日结 Mapper
 * <br/>
 * 这张表只有一个用途：把"某智能体某天已经用掉多少秒"落到库里，
 * 好让后端重启后仍能接着算，不至于把免费额度聊穿。
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface RealtimeUsageMapper {

    /**
     * 累加当日用量（行不存在则插入），一条 SQL 完成 upsert，不依赖事务
     *
     * @param agentId   智能体ID
     * @param usageDate 自然日，yyyy-MM-dd
     * @param seconds   本次新增秒数
     * @return 影响行数
     */
    @Insert("INSERT INTO realtime_usage_daily (agent_id, usage_date, seconds, call_count) "
            + "VALUES (#{agentId}, #{usageDate}, #{seconds}, 1) "
            + "ON DUPLICATE KEY UPDATE seconds = seconds + #{seconds}, call_count = call_count + 1")
    int accumulate(@Param("agentId") Long agentId,
                   @Param("usageDate") String usageDate,
                   @Param("seconds") long seconds);

    /**
     * 查某智能体某日已累计的秒数
     *
     * @param agentId   智能体ID
     * @param usageDate 自然日，yyyy-MM-dd
     * @return 已累计秒数，无记录返回 null
     */
    @Select("SELECT seconds FROM realtime_usage_daily WHERE agent_id = #{agentId} AND usage_date = #{usageDate}")
    Long findSeconds(@Param("agentId") Long agentId,
                     @Param("usageDate") String usageDate);

    /**
     * 查某智能体某日已累计的通话数
     *
     * @param agentId   智能体ID
     * @param usageDate 自然日，yyyy-MM-dd
     * @return 已累计通话数，无记录返回 null
     */
    @Select("SELECT call_count FROM realtime_usage_daily WHERE agent_id = #{agentId} AND usage_date = #{usageDate}")
    Long findCallCount(@Param("agentId") Long agentId,
                       @Param("usageDate") String usageDate);

    /**
     * 累加当日 token 用量与成本（行不存在则插入），与 {@link #accumulate} 共用同一行
     *
     * @param agentId          智能体ID
     * @param usageDate        自然日，yyyy-MM-dd
     * @param promptTokens     本次新增输入 token
     * @param completionTokens 本次新增输出 token
     * @param cost             本次新增成本（元），单价未配时为 0
     * @return 影响行数
     */
    @Insert("INSERT INTO realtime_usage_daily (agent_id, usage_date, prompt_tokens, completion_tokens, cost) "
            + "VALUES (#{agentId}, #{usageDate}, #{promptTokens}, #{completionTokens}, #{cost}) "
            + "ON DUPLICATE KEY UPDATE prompt_tokens = prompt_tokens + #{promptTokens}, "
            + "completion_tokens = completion_tokens + #{completionTokens}, cost = cost + #{cost}")
    int accumulateTokens(@Param("agentId") Long agentId,
                         @Param("usageDate") String usageDate,
                         @Param("promptTokens") long promptTokens,
                         @Param("completionTokens") long completionTokens,
                         @Param("cost") java.math.BigDecimal cost);

    /**
     * 查某智能体某日已累计的成本
     *
     * @param agentId   智能体ID
     * @param usageDate 自然日，yyyy-MM-dd
     * @return 已累计成本，无记录返回 null
     */
    @Select("SELECT cost FROM realtime_usage_daily WHERE agent_id = #{agentId} AND usage_date = #{usageDate}")
    java.math.BigDecimal findCost(@Param("agentId") Long agentId,
                                  @Param("usageDate") String usageDate);
}
