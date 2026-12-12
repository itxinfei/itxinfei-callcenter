package com.itxinfei.callcenter.aster.dbs.dao.asterisk.mapper;

import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.mapper.XfhjBaseMapper;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.exception.XfhjException;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.TransportsDO;

/**
 * @author mr.g
 */
@Mapper
public interface TransportsMapper extends XfhjBaseMapper<TransportsDO> {

    /**
     * 获取默认的transport
     * @return transport
     */
    default String get() {
        TransportsDO transport = selectOneByQuery(Wrappers.getQueryWrapper().limit(1));
        if (transport == null) {
            throw new XfhjException(500, "请先配置Transport");
        }
        return transport.getId();
    }
}
