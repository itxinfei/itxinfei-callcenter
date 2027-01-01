package com.itxinfei.callcenter.aster.internal.dto;

import java.time.Duration;

/**
 * @author itxinfei（心飞为你飞）
 *
 * @param idleDuration 空闲时长
 * @param idleSay 空闲时说的话
 */
public record AsrIdle(Duration idleDuration, String idleSay) {
}
