package com.itxinfei.callcenter.aster.dbs.dao.cdr;

import com.itxinfei.callcenter.aster.constants.CallHangStateEnum;
import com.itxinfei.callcenter.aster.constants.CallOutTypeEnum;
import com.itxinfei.callcenter.aster.constants.CallStateEnum;
import com.itxinfei.callcenter.aster.constants.CallTypeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.mapper.CdrStatsMapper;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatStateLogDao;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDetailDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallTransferInfoDO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrQueryVO;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantContextHolder;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 通话记录查询。数据由 Asterisk AGI 链路写入，本模块只读，不提供编辑与删除。
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
@RequiredArgsConstructor
public class CdrDao {

    private final CallInfoDao callInfoDao;
    private final CallInfoDetailDao callInfoDetailDao;
    private final CallTransferInfoDao callTransferInfoDao;
    private final CdrStatsMapper cdrStatsMapper;
    private final CallSeatStateLogDao callSeatStateLogDao;

    public Pg<CallInfoDO> page(CdrQueryVO query, Date start, Date end) {
        return callInfoDao.getMapper().pageAs(PaginationContext.page(), buildWrapper(query, start, end),
                CallInfoDO.class);
    }

    /** 导出行数上限由调用方控制，避免一次把整张表拉进内存 */
    public List<CallInfoDO> listForExport(CdrQueryVO query, Date start, Date end, int limit) {
        return callInfoDao.getMapper().selectListByQuery(buildWrapper(query, start, end).limit(limit));
    }

    public long countForExport(CdrQueryVO query, Date start, Date end) {
        return callInfoDao.getMapper().selectCountByQuery(buildWrapper(query, start, end));
    }

    private QueryWrapper buildWrapper(CdrQueryVO query, Date start, Date end) {
        return Wrappers.getQueryWrapper()
                .like(CallInfoDO::getPhone, query.getPhone(), Fc.isNotBlank(query.getPhone()))
                .eq(CallInfoDO::getType, CallTypeEnum.valueOf(query.getType()), !Fc.isNull(query.getType()))
                .eq(CallInfoDO::getOutType, CallOutTypeEnum.valueOf(query.getOutType()), !Fc.isNull(query.getOutType()))
                .eq(CallInfoDO::getExtension, query.getExtension(), Fc.isNotBlank(query.getExtension()))
                .like(CallInfoDO::getChannelLine, query.getChannelLine(), Fc.isNotBlank(query.getChannelLine()))
                .eq(CallInfoDO::getState, CallStateEnum.valueOf(query.getState()), !Fc.isNull(query.getState()))
                .eq(CallInfoDO::getHangupState, CallHangStateEnum.valueOf(query.getHangupState()), !Fc.isNull(query.getHangupState()))
                .eq(CallInfoDO::getIsTransfer, query.getIsTransfer(), !Fc.isNull(query.getIsTransfer()))
                // 念稿循环排查：只看有重复的，或只看干净的
                .gt(CallInfoDO::getRepeatCount, 0, Boolean.TRUE.equals(query.getHasRepeat()))
                .le(CallInfoDO::getRepeatCount, 0, Boolean.FALSE.equals(query.getHasRepeat()))
                .eq(CallInfoDO::getLinkedId, query.getLinkedId(), Fc.isNotBlank(query.getLinkedId()))
                .ge(CallInfoDO::getCallTime, start, !Fc.isNull(start))
                .le(CallInfoDO::getCallTime, end, !Fc.isNull(end))
                .orderBy(CallInfoDO::getCallTime, false)
                .orderBy(CallInfoDO::getId, false);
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

    public Map<String, Object> aiShare(Date start, Date end) {
        return cdrStatsMapper.selectAiShare(start, end, TenantContextHolder.getTenantCode());
    }

    public List<Map<String, Object>> hourly(Date start, Date end) {
        return cdrStatsMapper.selectHourly(start, end, TenantContextHolder.getTenantCode());
    }

    public List<Map<String, Object>> halfHourly(Date start, Date end) {
        return cdrStatsMapper.selectHalfHourly(start, end, TenantContextHolder.getTenantCode());
    }

    public List<Map<String, Object>> seatReport(Date start, Date end, int limit) {
        return cdrStatsMapper.selectSeatReport(openStart(start), openEnd(end), TenantContextHolder.getTenantCode(), limit);
    }

    public List<Map<String, Object>> lineReport(Date start, Date end, int limit) {
        return cdrStatsMapper.selectLineReport(openStart(start), openEnd(end), TenantContextHolder.getTenantCode(), limit);
    }

    public List<Map<String, Object>> queueReport(Date start, Date end, int limit) {
        return cdrStatsMapper.selectQueueReport(openStart(start), openEnd(end), TenantContextHolder.getTenantCode(), limit);
    }

    /** 坐席工时：按闭区间 [start, finish) 聚合状态流水段，跨边界的段由 SQL 裁剪 */
    public List<Map<String, Object>> seatWorktime(LocalDateTime start, LocalDateTime finish) {
        return callSeatStateLogDao.selectSeatWorktime(start, finish, TenantContextHolder.getTenantCode());
    }

    /** 报表接口允许不传时间：不传开始时间就从头统计，不传结束时间统计到当前 */
    private Date openStart(Date start) {
        return start == null ? new Date(0L) : start;
    }

    private Date openEnd(Date end) {
        return end == null ? new Date() : end;
    }
}
