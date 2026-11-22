package com.qidiangk.smart.aster.service;

import com.qidiangk.smart.aster.dbs.entity.cdr.CallInfoDO;
import com.qidiangk.smart.aster.dbs.entity.cdr.CallInfoDetailDO;
import com.qidiangk.smart.aster.dbs.entity.cdr.CallTransferInfoDO;
import com.qidiangk.smart.aster.pojo.vo.cdr.CdrDetailVO;
import com.qidiangk.smart.aster.pojo.vo.cdr.CdrQueryVO;
import com.qidiangk.smart.aster.pojo.vo.cdr.CdrRecordingVO;
import com.qidiangk.smart.aster.pojo.vo.cdr.CdrStatsVO;
import top.jpower.core.util.rsp.Pg;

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
}
