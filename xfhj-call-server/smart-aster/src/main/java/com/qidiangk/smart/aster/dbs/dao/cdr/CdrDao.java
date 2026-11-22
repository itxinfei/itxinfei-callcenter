package com.qidiangk.smart.aster.dbs.dao.cdr;

import com.qidiangk.smart.aster.constants.CallHangStateEnum;
import com.qidiangk.smart.aster.constants.CallOutTypeEnum;
import com.qidiangk.smart.aster.constants.CallStateEnum;
import com.qidiangk.smart.aster.constants.CallTypeEnum;
import com.qidiangk.smart.aster.dbs.dao.cdr.mapper.CdrStatsMapper;
import com.qidiangk.smart.aster.dbs.entity.cdr.CallInfoDO;
import com.qidiangk.smart.aster.dbs.entity.cdr.CallInfoDetailDO;
import com.qidiangk.smart.aster.dbs.entity.cdr.CallTransferInfoDO;
import com.qidiangk.smart.aster.pojo.vo.cdr.CdrQueryVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import top.jpower.core.dbs.dbs.dao.JpowerServiceImpl;
import top.jpower.core.dbs.page.PaginationContext;
import top.jpower.core.dbs.support.Wrappers;
import top.jpower.core.dbs.tenant.TenantContextHolder;
import top.jpower.core.util.rsp.Pg;
import top.jpower.core.util.utils.Fc;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 通话记录查询。数据由 Asterisk AGI 链路写入，本模块只读，不提供编辑与删除。
 *
 * @author 心飞
 */
@Repository
@RequiredArgsConstructor
public class CdrDao {

    private final CallInfoDao callInfoDao;
    private final CallInfoDetailDao callInfoDetailDao;
    private final CallTransferInfoDao callTransferInfoDao;
    private final CdrStatsMapper cdrStatsMapper;

    public Pg<CallInfoDO> page(CdrQueryVO query, Date start, Date end) {
        return callInfoDao.getMapper().pageAs(PaginationContext.page(), Wrappers.getQueryWrapper()
                .like(CallInfoDO::getPhone, query.getPhone(), Fc.isNotBlank(query.getPhone()))
                .eq(CallInfoDO::getType, CallTypeEnum.valueOf(query.getType()), !Fc.isNull(query.getType()))
                .eq(CallInfoDO::getOutType, CallOutTypeEnum.valueOf(query.getOutType()), !Fc.isNull(query.getOutType()))
                .eq(CallInfoDO::getExtension, query.getExtension(), Fc.isNotBlank(query.getExtension()))
                .like(CallInfoDO::getChannelLine, query.getChannelLine(), Fc.isNotBlank(query.getChannelLine()))
                .eq(CallInfoDO::getState, CallStateEnum.valueOf(query.getState()), !Fc.isNull(query.getState()))
                .eq(CallInfoDO::getHangupState, CallHangStateEnum.valueOf(query.getHangupState()), !Fc.isNull(query.getHangupState()))
                .eq(CallInfoDO::getIsTransfer, query.getIsTransfer(), !Fc.isNull(query.getIsTransfer()))
                .eq(CallInfoDO::getLinkedId, query.getLinkedId(), Fc.isNotBlank(query.getLinkedId()))
                .ge(CallInfoDO::getCallTime, start, !Fc.isNull(start))
                .le(CallInfoDO::getCallTime, end, !Fc.isNull(end))
                .orderBy(CallInfoDO::getCallTime, false)
                .orderBy(CallInfoDO::getId, false),
                CallInfoDO.class);
    }

    public CallInfoDO getCall(Long id) {
        return callInfoDao.getById(id);
    }

    public List<CallInfoDetailDO> listMessages(Long callId) {
        return callInfoDetailDao.listByCallInfoId(callId);
    }

    public List<CallTransferInfoDO> listTransfers(Long callId) {
        return callTransferInfoDao.list(Wrappers.getQueryWrapper()
                .eq(CallTransferInfoDO::getCallInfoId, callId)
                .orderBy(CallTransferInfoDO::getReadyTime, true)
                .orderBy(CallTransferInfoDO::getCreateTime, true));
    }

    public Map<String, Object> stats(Date start, Date end) {
        return cdrStatsMapper.selectStats(start, end, TenantContextHolder.getTenantCode());
    }
}
