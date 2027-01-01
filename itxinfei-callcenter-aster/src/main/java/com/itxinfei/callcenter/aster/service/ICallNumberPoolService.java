package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.number.CallNumberPoolDO;
import com.itxinfei.callcenter.aster.pojo.vo.number.NumberPoolNextVO;
import com.itxinfei.callcenter.aster.pojo.vo.number.NumberPoolQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.number.NumberPoolRelAssignVO;
import com.itxinfei.callcenter.aster.pojo.vo.number.NumberPoolRelVO;
import com.itxinfei.callcenter.aster.pojo.vo.number.NumberPoolVO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;

import java.util.List;

/**
 * 号码池服务
 *
 * @author itxinfei（心飞为你飞）
 */
public interface ICallNumberPoolService extends BaseService<CallNumberPoolDO> {

    Pg<NumberPoolVO> page(NumberPoolQueryVO query);

    /** 详情出参只带业务字段，基类内部口径不外泄 */
    NumberPoolVO detail(Long id);

    boolean create(CallNumberPoolDO pool);

    boolean updatePool(CallNumberPoolDO pool);

    /**
     * 删除号码池，同时清理号码关系
     */
    boolean delete(Long id);

    boolean changeEnabled(Long id, Boolean enabled);

    List<NumberPoolVO> listEnabled();

    /**
     * 号码池内的号码
     */
    List<NumberPoolRelVO> listNumbers(Long poolId);

    /**
     * 覆盖式分配号码：传入的集合即该池最终成员
     */
    boolean assignNumbers(Long poolId, List<NumberPoolRelAssignVO> numbers);

    boolean removeNumber(Long poolId, Long numberId);

    /**
     * 按池策略取下一个外显号码；type 为号码类型，缺省取主叫显号
     */
    NumberPoolNextVO next(Long poolId, Integer type);
}
