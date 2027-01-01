package com.itxinfei.callcenter.aster.internal.dto;

/**
 * @author itxinfei（心飞为你飞）
 *
 * @param say 不打断得话语
 * @param isPrecise 是否精确识别
 */
public record AsrNoInterrupt(String say, Boolean isPrecise) {
}
