package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.AiShareVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrDetailVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrDimensionStatVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrMessageVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrRecordingContentVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrRecordingVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrStatsVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CallInfoVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.SeatWorktimeVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.TransferVO;
import com.itxinfei.callcenter.platform.rsp.Pg;

import java.util.List;

/**
 * 通话记录查询服务
 *
 * @author itxinfei（心飞为你飞）
 */
public interface ICallCdrService {

    Pg<CallInfoVO> page(CdrQueryVO query);

    CdrDetailVO detail(Long id);

    List<CdrMessageVO> messages(Long id);

    List<TransferVO> transfers(Long id);

    CdrRecordingVO recording(Long id);

    /**
     * 取录音字节（批 80：越权收口）。
     *
     * <p>先按 callId 做归属校验（跨租户 / 不存在直接失败），再经 Feign 取文件字节；
     * 无对象存储录音（本地 Asterisk 路径、未上传）时返回 {@code null}。
     */
    CdrRecordingContentVO recordingContent(Long id);

    CdrStatsVO stats(String date);

    /**
     * AI 与人工服务占比：begin/end 为 yyyy-MM-dd 闭区间，不传取今天
     */
    AiShareVO aiShare(String begin, String end);

    /**
     * 坐席工时：在线 / 通话 / 示忙 / 空闲时长与占用率；begin/end 为 yyyy-MM-dd 闭区间，不传取今天
     */
    List<SeatWorktimeVO> seatWorktime(String begin, String end);

    /**
     * 多维报表：dimension 取 seat（按分机）或 line（按中继线路）
     */
    List<CdrDimensionStatVO> report(String dimension, CdrQueryVO query);

    /**
     * 按当前筛选条件导出 CSV（UTF-8 BOM，Excel 可直接打开）
     */
    byte[] exportCsv(CdrQueryVO query);
}
