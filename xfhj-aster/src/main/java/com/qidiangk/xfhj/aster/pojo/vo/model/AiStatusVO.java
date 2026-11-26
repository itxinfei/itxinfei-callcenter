package com.qidiangk.xfhj.aster.pojo.vo.model;

/**
 * AI 能力状态：供管理端判断「这个进程到底能不能跑大模型」，
 * 未配置 API Key 时 AI 相关页面给出配置引导而不是报错。
 *
 * @param configured 是否已装载大模型客户端
 */
public record AiStatusVO(boolean configured) {
}
