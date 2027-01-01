package com.itxinfei.callcenter.aster.dbs.dao.cdr.mapper;

import com.itxinfei.callcenter.aster.dbs.entity.cdr.CdrExportAuditDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * CDR 导出审计 Mapper
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface CdrExportAuditMapper extends CallcenterBaseMapper<CdrExportAuditDO> {
}
