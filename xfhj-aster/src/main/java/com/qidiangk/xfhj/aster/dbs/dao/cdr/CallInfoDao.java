package com.qidiangk.xfhj.aster.dbs.dao.cdr;


import org.springframework.stereotype.Repository;
import com.qidiangk.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.qidiangk.xfhj.aster.dbs.dao.cdr.mapper.CallInfoMapper;
import com.qidiangk.xfhj.aster.dbs.entity.cdr.CallInfoDO;
import com.qidiangk.xfhj.platform.dbs.support.Wrappers;

@Repository
public class CallInfoDao extends JpowerServiceImpl<CallInfoMapper, CallInfoDO> {

    /**
     * 根据linkedId查询通话记录
     * @return 通话记录
     */
    public CallInfoDO getByLinkedId(String uniqueId) {
        return super.getOne(Wrappers.getQueryWrapper().eq(CallInfoDO::getLinkedId, uniqueId));
    }
}
