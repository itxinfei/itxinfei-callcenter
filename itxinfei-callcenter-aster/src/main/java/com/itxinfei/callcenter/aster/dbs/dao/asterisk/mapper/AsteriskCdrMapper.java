package com.itxinfei.callcenter.aster.dbs.dao.asterisk.mapper;

import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.AsteriskCdrDO;

/**
 * Asterisk CDR Mapper（只读）
 *
 * @author itxinfei
 */
@Mapper
public interface AsteriskCdrMapper extends CallcenterBaseMapper<AsteriskCdrDO> {
}
