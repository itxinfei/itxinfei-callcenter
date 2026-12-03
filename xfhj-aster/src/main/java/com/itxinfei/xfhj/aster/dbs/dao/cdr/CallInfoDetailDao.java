package com.itxinfei.xfhj.aster.dbs.dao.cdr;


import com.itxinfei.xfhj.aster.dbs.dao.cdr.mapper.CallInfoDetailMapper;
import com.itxinfei.xfhj.aster.dbs.dao.cdr.mapper.CallInfoMapper;
import com.itxinfei.xfhj.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.xfhj.aster.dbs.entity.cdr.CallInfoDetailDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.itxinfei.xfhj.platform.dbs.support.Wrappers;

import java.sql.Wrapper;
import java.util.List;

@Repository
public class CallInfoDetailDao extends JpowerServiceImpl<CallInfoDetailMapper, CallInfoDetailDO> {

    /**
     * 根据通话记录ID查询
     */
    public List<CallInfoDetailDO> listByCallInfoId(Long id) {
        return super.list(Wrappers.getQueryWrapper().eq(CallInfoDetailDO::getCallId, id).orderBy(CallInfoDetailDO::getCreateTime).asc());
    }
}
