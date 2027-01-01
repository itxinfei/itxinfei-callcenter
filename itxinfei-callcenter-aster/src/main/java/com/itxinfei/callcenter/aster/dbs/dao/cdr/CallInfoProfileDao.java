package com.itxinfei.callcenter.aster.dbs.dao.cdr;

import com.itxinfei.callcenter.aster.dbs.dao.cdr.mapper.CallInfoProfileMapper;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoProfileDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;

/**
 * 用户画像 Dao
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallInfoProfileDao extends CallcenterCrudService<CallInfoProfileMapper, CallInfoProfileDO> {
}
