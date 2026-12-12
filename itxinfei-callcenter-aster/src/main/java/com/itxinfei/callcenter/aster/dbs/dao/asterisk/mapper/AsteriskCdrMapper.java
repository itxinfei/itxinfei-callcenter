package com.itxinfei.callcenter.aster.dbs.dao.asterisk.mapper;

import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.mapper.XfhjBaseMapper;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.AsteriskCdrDO;

/**
 * Asterisk CDR Mapper（只读）
 *
 * @author 心飞
 */
@Mapper
public interface AsteriskCdrMapper extends XfhjBaseMapper<AsteriskCdrDO> {
}
