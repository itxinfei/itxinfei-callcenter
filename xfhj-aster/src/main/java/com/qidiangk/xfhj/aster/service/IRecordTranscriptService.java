package com.qidiangk.xfhj.aster.service;

import com.qidiangk.xfhj.aster.dbs.entity.realtime.CallRecordTranscriptDO;

/**
 * 录音转写文本服务：人工/纯 IVR 通话只有录音没有对话文本，
 * 录音回传后异步送 ASR 转写并落库，供质检（source=ASR）、通话详情使用。
 *
 * @author 心飞
 */
public interface IRecordTranscriptService {

    /**
     * 录音回写成功后触发转写，异步执行不阻塞录音链路。
     *
     * <p>幂等：同一通话已成功转写过就直接跳过；录音重复上传、补传脚本重跑都不会重复花钱。
     * 已有对话文本的通话（智能体/AI 链路）不转写，避免浪费 ASR 额度。</p>
     *
     * @param callId 通话记录ID（call_info.id）
     * @param fileId 已落存储的录音文件ID（tb_resource_file.id）
     */
    void trigger(Long callId, Long fileId);

    /**
     * 按通话记录ID取转写文本。
     *
     * @return 转写记录，没有（未触发、无录音、已有对话文本被跳过）返回 {@code null}
     */
    CallRecordTranscriptDO getByCallId(Long callId);

    /**
     * 手动重试转写：已成功的直接返回 true，失败或未转写的重新送一次 ASR。
     *
     * @return true 表示当前已有可用的转写文本
     */
    boolean retry(Long callId);

    /**
     * 补偿扫描：把失败或待转写的记录重新送一次 ASR，兜住实时触发漏掉（进程重启、线程池拒绝、临时故障）的通话。
     *
     * <p>只处理 {@code retryCount < maxRetry} 且距上次尝试超过最小间隔的记录，单次限量，避免集中重试打爆 ASR 配额。
     * 转写耗时约等于音频时长，逐条触发为异步执行，本方法立即返回。</p>
     *
     * @return 本次触发的转写条数
     */
    int compensate();
}
