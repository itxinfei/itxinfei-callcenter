package com.itxinfei.callcenter.aster.service.support;

/**
 * 预测拨号的核心算法：按最近一段真实外呼的接通率，动态决定本任务的并发路数。
 *
 * <p>固定并发的毛病是接通率一变就失衡：接得少还猛打，客户体验和线路封停风险都上来；
 * 接得多又不敢加，机器人通道闲在那里。这里的输入全部来自已回写的真实结果，
 * 纯函数、可单测，不掺任何外部依赖。</p>
 *
 * <p>公式：{@code 并发 = 目标每小时触达量 × 单通占用通道秒数 / 3600 / 接通率}。
 * 单通占用 = 平均通话时长 + 两次呼叫间隔，与调度器的 {@code restSeconds} 口径一致。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
public final class PacingPlanner {

    /** 样本太少时不动并发，避免刚启动（或只打过一两通）就把并发压到地板 */
    public static final int MIN_SAMPLE = 5;

    /** 接通率低于该值时按最低并发打，不再满负荷外呼 */
    public static final double RATE_FLOOR = 0.05;

    /** 平均时长取不到时的兜底值（秒） */
    public static final int DEFAULT_TALK_SECONDS = 60;

    /** 未显式指定时的每路每小时目标触达量 */
    public static final int DEFAULT_TARGET_HOURLY = 30;

    private PacingPlanner() {
    }

    /**
     * @param robotNum       任务配置的最大并发（硬上限）
     * @param targetHourly   期望每路每小时触达的客户数，<=0 用默认值
     * @param answerRate     最近一段的接通率（0~1），样本不足传 NaN
     * @param avgTalkSeconds 最近一段的平均通话时长（秒），可为 null 走兜底
     * @param gapSeconds     两次呼叫之间的间隔（秒），对应 restSeconds
     * @param sampleSize     参与统计的样本量
     * @param minConcurrency 允许降到的最低并发，至少 1
     * @return 本轮建议并发，范围 [minConcurrency, robotNum]
     */
    public static int plan(int robotNum, int targetHourly, double answerRate,
                           Integer avgTalkSeconds, int gapSeconds, int sampleSize, int minConcurrency) {
        int max = Math.max(1, robotNum);
        if (sampleSize < MIN_SAMPLE || Double.isNaN(answerRate)) {
            // 没数据就别猜：维持配置的并发，等样本攒够再由下一轮调整
            return max;
        }
        int target = targetHourly <= 0 ? DEFAULT_TARGET_HOURLY : targetHourly;
        int talk = avgTalkSeconds == null || avgTalkSeconds < 0 ? DEFAULT_TALK_SECONDS : avgTalkSeconds;
        double rate = Math.max(answerRate, RATE_FLOOR);
        double occupied = talk + Math.max(0, gapSeconds);
        int planned = (int) Math.ceil(target * occupied / 3600.0 / rate);
        int floor = Math.max(1, Math.min(minConcurrency, max));
        return Math.max(floor, Math.min(max, planned));
    }
}
