package com.qidiangk.xfhj.aster.service;

import com.qidiangk.xfhj.aster.dbs.entity.number.CallNumberDO;
import com.qidiangk.xfhj.aster.pojo.vo.number.NumberQueryVO;
import com.qidiangk.xfhj.platform.dbs.service.BaseService;
import com.qidiangk.xfhj.platform.rsp.Pg;

/**
 * 号码服务
 *
 * @author 心飞
 */
public interface ICallNumberService extends BaseService<CallNumberDO> {

    Pg<CallNumberDO> page(NumberQueryVO query);

    boolean create(CallNumberDO number);

    boolean updateNumber(CallNumberDO number);

    /**
     * 删除号码，同时清理它在各号码池中的关系
     */
    boolean delete(Long id);

    boolean changeEnabled(Long id, Boolean enabled);
}
