package com.itxinfei.callcenter.aster.dbs.dao.cdr;

import com.itxinfei.callcenter.aster.dbs.dao.cdr.mapper.CdrExportAuditMapper;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CdrExportAuditDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;

/**
 * CDR 导出审计 DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CdrExportAuditDao extends CallcenterCrudService<CdrExportAuditMapper, CdrExportAuditDO> {
}
