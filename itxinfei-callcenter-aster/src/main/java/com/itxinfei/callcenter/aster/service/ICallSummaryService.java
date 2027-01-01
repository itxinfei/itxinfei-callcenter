package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.pojo.vo.summary.SummaryListVO;
import com.itxinfei.callcenter.aster.pojo.vo.summary.SummaryQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.summary.SummaryVO;
import com.itxinfei.callcenter.platform.rsp.Pg;

/**
 * AI 通话摘要服务
 *
 * <p>挂机后按轮次文本自动生成一通电话的摘要与意向标签；未配置大模型 API Key 时整体跳过，
 * 不影响通话链路。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
public interface ICallSummaryService {

    /**
     * 分页查询摘要（带号码/时间）
     */
    Pg<SummaryListVO> page(SummaryQueryVO query);

    /**
     * 按通话ID取摘要，出参为 {@link SummaryVO}（DEC-17：不再裸返实体）；未生成时返回 null。
     */
    SummaryVO detail(Long callId);

    /**
     * 手动重新生成（同步执行，失败只记日志）
     */
    void regenerate(Long callId);

    /**
     * 挂机自动触发（异步执行，异常全部吞掉，绝不阻塞呼叫链路）
     */
    void generateOnHangup(Long callId);
}
