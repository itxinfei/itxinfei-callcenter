package com.qidiangk.xfhj.aster.service;

import com.qidiangk.xfhj.aster.dbs.entity.cdr.CallInfoDO;
import com.qidiangk.xfhj.aster.dbs.entity.cdr.CallInfoDetailDO;
import com.qidiangk.xfhj.aster.dbs.entity.cdr.CallTransferInfoDO;
import com.qidiangk.xfhj.aster.pojo.vo.cdr.AiShareVO;
import com.qidiangk.xfhj.aster.pojo.vo.cdr.CdrDetailVO;
import com.qidiangk.xfhj.aster.pojo.vo.cdr.CdrDimensionStatVO;
import com.qidiangk.xfhj.aster.pojo.vo.cdr.CdrQueryVO;
import com.qidiangk.xfhj.aster.pojo.vo.cdr.CdrRecordingVO;
import com.qidiangk.xfhj.aster.pojo.vo.cdr.CdrStatsVO;
import com.qidiangk.xfhj.platform.rsp.Pg;

import java.util.List;

/**
 * 通话记录查询服务
 *
 * @author 心飞
 */
public interface ICallCdrService {

    Pg<CallInfoDO> page(CdrQueryVO query);

    CdrDetailVO detail(Long id);

    List<CallInfoDetailDO> messages(Long id);

    List<CallTransferInfoDO> transfers(Long id);

    CdrRecordingVO recording(Long id);

    CdrStatsVO stats(String date);

    /**
     * AI 与人工服务占比：begin/end 为 yyyy-MM-dd 闭区间，不传取今天
     */
    AiShareVO aiShare(String begin, String end);

    /**
     * 多维报表：dimension 取 seat（按分机）或 line（按中继线路）
     */
    List<CdrDimensionStatVO> report(String dimension, CdrQueryVO query);

    /**
     * 按当前筛选条件导出 CSV（UTF-8 BOM，Excel 可直接打开）
     */
    byte[] exportCsv(CdrQueryVO query);
}
