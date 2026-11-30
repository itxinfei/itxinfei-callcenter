package com.qidiangk.xfhj.aster.dbs.dao.asterisk.mapper;

import org.apache.ibatis.annotations.Mapper;
import com.qidiangk.xfhj.platform.dbs.mapper.JpowerBaseMapper;
import com.qidiangk.xfhj.platform.dbs.support.Wrappers;
import com.qidiangk.xfhj.platform.exception.JpowerException;
import com.qidiangk.xfhj.aster.dbs.entity.asterisk.TransportsDO;

/**
 * @author mr.g
 */
@Mapper
public interface TransportsMapper extends JpowerBaseMapper<TransportsDO> {

    /**
     * 获取默认的transport
     * @return transport
     */
    default String get() {
        TransportsDO transport = selectOneByQuery(Wrappers.getQueryWrapper().limit(1));
        if (transport == null) {
            throw new JpowerException(500, "请先配置Transport");
        }
        return transport.getId();
    }
}
