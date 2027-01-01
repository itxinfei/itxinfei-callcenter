package com.itxinfei.callcenter.aster.realtime.seat;

import cn.hutool.core.util.StrUtil;

import java.util.List;

/**
 * 客户情绪粗判：坐席助手预警用。
 * <p>
 * 只用转写文本做规则判定，不调外部模型——目标是「这句明显带火气」就提醒坐席，
 * 宁可漏报也不靠模型延迟拖慢通话。判定口径分两级：
 * <ul>
 *   <li><b>强信号</b>：辱骂、投诉、曝光、退款索赔这类明确攻击性词，命中一个即负面；</li>
 *   <li><b>弱信号</b>：不耐烦、质问语气，需要累计到阈值才负面，避免单说一句「怎么还」就报警。</li>
 * </ul>
 * 词表内置在代码里；上线后可下沉到配置或知识库，也可以后续换成 LLM 逐句打分（本检测器无状态、可替换）。
 *
 * @author itxinfei（心飞为你飞）
 */
public final class EmotionDetector {

    /** 触发负面所需最低分 */
    private static final double THRESHOLD = 1.0;
    /** 强信号单词分值 */
    private static final double STRONG_SCORE = 1.0;
    /** 弱信号单个词分值 */
    private static final double WEAK_SCORE = 0.5;
    /** 连续感叹号额外加分（一次性） */
    private static final double EXCLAIM_SCORE = 0.5;

    private static final List<String> STRONG_WORDS = List.of(
            "傻逼", "滚蛋", "滚开", "草泥马", "妈的", "他妈的",
            "投诉你", "投诉你们", "曝光", "315", "消协", "骗子", "骗人",
            "垃圾公司", "什么破", "太差了", "气死我", "烦死了", "受不了了",
            "不要脸", "坑人", "有没有人管", "什么态度", "怎么服务的");

    private static final List<String> WEAK_WORDS = List.of(
            "不满意", "生气", "失望", "还没弄好", "一直等", "等很久",
            "没人接", "搞什么", "不是说了吗", "到底行不行", "几个意思", "搞错",
            "气人", "离谱", "无语", "天天", "总是", "又坏了",
            "退钱", "退款", "赔偿", "投诉", "举报");

    private EmotionDetector() {
    }

    /**
     * 判定一句客户转写是否带明显负面情绪。
     *
     * @param text 转写文本，可为 null/空白
     * @return {@link Hit}；空白文本一律不命中
     */
    public static Hit detect(String text) {
        if (StrUtil.isBlank(text)) {
            return new Hit(false, 0, null);
        }
        String lower = text.toLowerCase();
        int strongCount = countWords(lower, STRONG_WORDS);
        int weakCount = countWords(lower, WEAK_WORDS);
        // 只按“出现的不同词”计数，同一句重复十遍「投诉」不该把分数刷穿
        double score = strongCount * STRONG_SCORE + weakCount * WEAK_SCORE;
        boolean exclaim = text.contains("！！") || text.chars().filter(c -> c == '!' || c == '！').count() >= 3;
        if (exclaim) {
            score += EXCLAIM_SCORE;
        }
        String hitWord = strongCount > 0 ? firstHit(lower, STRONG_WORDS)
                : (weakCount > 0 ? firstHit(lower, WEAK_WORDS) : null);
        boolean negative = strongCount > 0 || score >= THRESHOLD;
        return new Hit(negative, negative ? Math.max(score, THRESHOLD) : score, hitWord);
    }

    private static int countWords(String text, List<String> words) {
        int n = 0;
        for (String w : words) {
            if (text.contains(w)) {
                n++;
            }
        }
        return n;
    }

    private static String firstHit(String text, List<String> words) {
        for (String w : words) {
            if (text.contains(w)) {
                return w;
            }
        }
        return null;
    }

    /**
     * 判定结果。
     *
     * @param negative 是否达到负面阈值
     * @param score    得分（未达阈值时也有值，用于排查）
     * @param hit      命中的代表词，可为 null
     */
    public record Hit(boolean negative, double score, String hit) {
    }
}
