package com.itxinfei.callcenter.aster.dbs.dao.cdr;


import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.mapper.CallInfoMapper;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;

@Repository
public class CallInfoDao extends CallcenterCrudService<CallInfoMapper, CallInfoDO> {

    /**
     * 根据linkedId查询通话记录
     * @return 通话记录
     */
    public CallInfoDO getByLinkedId(String uniqueId) {
        return super.getOne(Wrappers.getQueryWrapper().eq(CallInfoDO::getLinkedId, uniqueId));
    }
}
