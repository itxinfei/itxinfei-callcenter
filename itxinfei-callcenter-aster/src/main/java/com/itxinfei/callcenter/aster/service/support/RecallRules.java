package com.itxinfei.callcenter.aster.service.support;

import cn.hutool.json.JSONUtil;
import com.itxinfei.callcenter.aster.constants.CallHangStateEnum;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.OutTaskDO;
import com.itxinfei.callcenter.aster.pojo.vo.outbound.ReCallRule;
import com.itxinfei.callcenter.platform.util.Fc;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 外呼任务的「按结果分级重呼」判定。
 *
 * <p>数据源优先级：{@code re_call_policy}（JSON）&gt; 旧的统一字段
 * （{@code re_call_status} + {@code re_call_num} + {@code re_call_minutes}）。
 * 这样老任务不改数据也照旧工作，新任务可以给空号、忙线配不同的次数与间隔。</p>
 *
 * <p>调度侧只做两件事：SQL 用「结果集合 + 全局最大次数 + 最早间隔」粗筛候选，
 * 再用 {@link #canRecall} 逐条按自己的阈值精确判定，避免为每个规则拼一段 OR 条件。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
public final class RecallRules {

    /** 单任务最多配置多少条分级规则，防止有人把 20 个结果全配一遍还不重样 */
    public static final int MAX_RULES = 20;

    /** 一次最多回调取号时粗筛的候选条数，超出说明历史堆积，先处理最早的那批 */
    public static final int SCAN_LIMIT = 50;

    private final List<ReCallRule> rules;

    private RecallRules(List<ReCallRule> rules) {
        this.rules = rules;
    }

    public static RecallRules empty() {
        return new RecallRules(List.of());
    }

    public List<ReCallRule> rules() {
        return rules;
    }

    public boolean isEmpty() {
        return rules.isEmpty();
    }

    /** 是否启用了重呼；为空表示这个任务不重呼 */
    public boolean enabled() {
        return !rules.isEmpty();
    }

    /** 参与重呼的结果码集合，用于 SQL 粗筛 */
    public List<Integer> results() {
        List<Integer> results = new ArrayList<>();
        for (ReCallRule rule : rules) {
            if (!results.contains(rule.getResult())) {
                results.add(rule.getResult());
            }
        }
        return results;
    }

    /** 所有规则里的最大次数，用于 SQL 粗筛的 count 上限 */
    public int maxTimes() {
        int max = 0;
        for (ReCallRule rule : rules) {
            max = Math.max(max, rule.getTimes());
        }
        return max;
    }

    /** 所有规则里的最小间隔，用于 SQL 粗筛的最早可呼时刻 */
    public int minMinutes() {
        int min = Integer.MAX_VALUE;
        for (ReCallRule rule : rules) {
            min = Math.min(min, rule.getMinutes());
        }
        return min;
    }

    /**
     * 从任务解析出分级规则。解析失败或字段缺失时回落到旧的统一字段；
     * 任务没开重呼时返回 {@link #empty()}。
     */
    public static RecallRules of(OutTaskDO task) {
        if (task == null) {
            return empty();
        }
        String policy = task.getReCallPolicy();
        if (Fc.isNotBlank(policy)) {
            try {
                List<ReCallRule> parsed = JSONUtil.toList(policy, ReCallRule.class);
                List<ReCallRule> valid = new ArrayList<>();
                for (ReCallRule rule : parsed) {
                    if (usable(rule)) {
                        valid.add(rule);
                    }
                }
                if (!valid.isEmpty()) {
                    return new RecallRules(valid);
                }
                log.warn("[RecallRules] 重呼策略里没有可用规则，回落统一字段==>>task={}", task.getId());
            } catch (Exception exception) {
                log.warn("[RecallRules] 重呼策略解析失败，回落统一字段==>>task={}, error={}",
                        task.getId(), exception.getMessage());
            }
        }
        if (!Boolean.TRUE.equals(task.getIsReCall())) {
            return empty();
        }
        List<Integer> status = task.getReCallStatus();
        Integer num = task.getReCallNum();
        if (status == null || status.isEmpty() || num == null || num <= 0) {
            return empty();
        }
        int times = Math.max(1, Math.min(10, num));
        int minutes = Math.max(1, Math.min(1440, Fc.toInt(task.getReCallMinutes(), 5)));
        List<ReCallRule> fallback = new ArrayList<>();
        for (Integer value : status) {
            if (value != null && CallHangStateEnum.valueOf(value) != null) {
                fallback.add(new ReCallRule(value, times, minutes));
            }
        }
        return fallback.isEmpty() ? empty() : new RecallRules(fallback);
    }

    /** 单条规则是否可用：结果必须是 CALL_STATE 里的值，次数 1-10，间隔 1-1440 分钟 */
    public static boolean usable(ReCallRule rule) {
        if (rule == null || rule.getResult() == null || CallHangStateEnum.valueOf(rule.getResult()) == null) {
            return false;
        }
        if (rule.getTimes() == null || rule.getTimes() < 1 || rule.getTimes() > 10) {
            return false;
        }
        return rule.getMinutes() != null && rule.getMinutes() >= 1 && rule.getMinutes() <= 1440;
    }

    /**
     * 这条已拨打记录现在能不能再呼。
     *
     * @param callResult   最近一次的挂断结果
     * @param count        已拨打次数
     * @param lastCallTime 最近一次的拨打时刻，为空视为立刻可呼
     * @param now          当前时刻
     */
    public boolean canRecall(Integer callResult, Integer count, LocalDateTime lastCallTime, LocalDateTime now) {
        if (callResult == null) {
            return false;
        }
        for (ReCallRule rule : rules) {
            if (rule.getResult().equals(callResult)) {
                // count 是「已拨打次数」，含首次；times 是「最多再呼几次」。
                // 判的是「已经重呼过几次是否到上限」，所以用 count-1 >= times 的等价写法，
                // 写成 count >= times 会少算一次，times=1 时永远不重呼（实测：忙/空号各只拨一次就结束）
                if (Fc.toInt(count, 0) > rule.getTimes()) {
                    return false;
                }
                if (lastCallTime == null) {
                    return true;
                }
                return !lastCallTime.isAfter(now.minusMinutes(rule.getMinutes()));
            }
        }
        return false;
    }
}
