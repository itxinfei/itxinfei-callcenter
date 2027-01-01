package com.itxinfei.callcenter.aster.constants;

import com.fasterxml.jackson.annotation.JsonValue;
import com.mybatisflex.annotation.EnumValue;

/**
 * 技能组分配策略（业务口径）
 * <p>
 * 与 Asterisk 队列策略的换算是 {@link #asteriskStrategy()}，落地值直接复用底座已有的
 * {@link QueueStrategyEnum}。「最长话后时长」在 Asterisk 没有原生策略，暂按 rrmemory 近似。
 *
 * @author itxinfei（心飞为你飞）
 */
public enum SkillStrategyEnum {

    RANDOM(0, "随机", QueueStrategyEnum.RANDOM),
    ROUND_ROBIN(1, "轮询", QueueStrategyEnum.RRMEMORY),
    LEAST_RECENT(2, "最长空闲", QueueStrategyEnum.LEASTRECENT),
    FEWEST_CALLS(3, "当天最少应答", QueueStrategyEnum.FEWESTCALLS),
    LONGEST_WRAPUP(4, "最长话后时长", QueueStrategyEnum.RRMEMORY);

    @EnumValue
    @JsonValue
    private final int value;

    private final String label;

    private final QueueStrategyEnum asteriskStrategy;

    SkillStrategyEnum(int value, String label, QueueStrategyEnum asteriskStrategy) {
        this.value = value;
        this.label = label;
        this.asteriskStrategy = asteriskStrategy;
    }

    public int getValue() {
        return value;
    }

    public String getLabel() {
        return label;
    }

    /**
     * 落库到 Asterisk queues.strategy 的策略
     */
    public QueueStrategyEnum asteriskStrategy() {
        return asteriskStrategy;
    }

    public static SkillStrategyEnum of(Integer value) {
        if (value == null) {
            return RANDOM;
        }
        for (SkillStrategyEnum item : values()) {
            if (item.value == value) {
                return item;
            }
        }
        return RANDOM;
    }
}
