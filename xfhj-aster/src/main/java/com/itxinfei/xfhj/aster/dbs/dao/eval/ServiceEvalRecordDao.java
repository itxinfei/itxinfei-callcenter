package com.itxinfei.xfhj.aster.dbs.dao.eval;

import com.itxinfei.xfhj.aster.dbs.dao.eval.mapper.ServiceEvalRecordMapper;
import com.itxinfei.xfhj.aster.dbs.entity.eval.ServiceEvalRecordDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.xfhj.platform.dbs.service.XfhjCrudService;

/**
 * 服务评价记录 DAO
 *
 * @author 心飞
 */
@Repository
public class ServiceEvalRecordDao extends XfhjCrudService<ServiceEvalRecordMapper, ServiceEvalRecordDO> {
}
