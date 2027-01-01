package com.itxinfei.callcenter.aster.dbs.dao.cdr;

import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.mapper.CallTransferInfoMapper;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallTransferInfoDO;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;

/**
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallTransferInfoDao extends CallcenterCrudService<CallTransferInfoMapper, CallTransferInfoDO> {

    /**
     * 根据callId获取最新的一条转接记录
     *
     * @param callId callId
     * @return CallTransferInfoDO
     */
    public CallTransferInfoDO getNewByCallId(Long callId) {
        return super.getOne(Wrappers.getQueryWrapper()
                .eq(CallTransferInfoDO::getCallInfoId, callId)
                .orderBy(CallTransferInfoDO::getCreateTime).desc().limit(1));
    }

}
