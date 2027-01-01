package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.number.CallNumberDO;
import com.itxinfei.callcenter.aster.pojo.vo.number.NumberQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.number.NumberVO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;

/**
 * 号码服务
 *
 * @author itxinfei（心飞为你飞）
 */
public interface ICallNumberService extends BaseService<CallNumberDO> {

    Pg<NumberVO> page(NumberQueryVO query);

    /** 详情出参只带业务字段，基类内部口径不外泄 */
    NumberVO detail(Long id);

    boolean create(CallNumberDO number);

    boolean updateNumber(CallNumberDO number);

    /**
     * 删除号码，同时清理它在各号码池中的关系
     */
    boolean delete(Long id);

    boolean changeEnabled(Long id, Boolean enabled);
}
