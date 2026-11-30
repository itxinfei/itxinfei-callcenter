package com.qidiangk.xfhj.aster.dbs.dao.cdr;

import org.springframework.stereotype.Repository;
import com.qidiangk.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.qidiangk.xfhj.aster.dbs.dao.cdr.mapper.CallTransferInfoMapper;
import com.qidiangk.xfhj.aster.dbs.entity.cdr.CallTransferInfoDO;
import com.qidiangk.xfhj.platform.dbs.support.Wrappers;

/**
 * @author mr.g
 */
@Repository
public class CallTransferInfoDao extends JpowerServiceImpl<CallTransferInfoMapper, CallTransferInfoDO> {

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
