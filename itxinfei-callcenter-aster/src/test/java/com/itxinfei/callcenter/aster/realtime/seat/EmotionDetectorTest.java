package com.itxinfei.callcenter.aster.realtime.seat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 客户情绪粗判：只验证「明显攻击性」必报、「正常业务用语」不误报。
 */
@DisplayName("EmotionDetector 客户情绪粗判")
class EmotionDetectorTest {

    @Test
    @DisplayName("明确辱骂与投诉威胁立即判负面")
    void detectsStrongWords() {
        assertTrue(EmotionDetector.detect("你们这就是骗子！").negative());
        assertTrue(EmotionDetector.detect("信不信我曝光你们").negative());
        assertTrue(EmotionDetector.detect("什么态度，我要投诉你").negative());
        assertEquals("曝光", EmotionDetector.detect("信不信我曝光你们").hit());
    }

    @Test
    @DisplayName("多个弱信号累计到阈值才判负面")
    void accumulatesWeakSignals() {
        assertFalse(EmotionDetector.detect("怎么还没弄好").negative());
        assertTrue(EmotionDetector.detect("怎么还没弄好，一直等，搞什么").negative());
    }

    @Test
    @DisplayName("单个业务中性词（退款/赔偿）不直接报警")
    void doesNotFlagNeutralBusinessWords() {
        assertFalse(EmotionDetector.detect("我想咨询一下退款流程").negative());
        assertFalse(EmotionDetector.detect("你好，请问赔偿标准是什么").negative());
    }

    @Test
    @DisplayName("连续感叹号 + 一个弱词够阈值")
    void exclamationAddsWeight() {
        assertTrue(EmotionDetector.detect("怎么还没弄好！！").negative());
        // 单个弱词不带强调时不报，避免误伤
        assertFalse(EmotionDetector.detect("怎么还没弄好").negative());
    }

    @Test
    @DisplayName("空白与正常语句不命中")
    void ignoresBlankAndNeutralText() {
        assertFalse(EmotionDetector.detect(null).negative());
        assertFalse(EmotionDetector.detect("   ").negative());
        assertFalse(EmotionDetector.detect("好的我知道了，谢谢").negative());
        assertNull(EmotionDetector.detect("好的我知道了").hit());
    }
}
