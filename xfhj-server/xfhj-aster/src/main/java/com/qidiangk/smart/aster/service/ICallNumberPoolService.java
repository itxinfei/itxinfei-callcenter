package com.qidiangk.smart.aster.service;

import com.qidiangk.smart.aster.dbs.entity.number.CallNumberPoolDO;
import com.qidiangk.smart.aster.pojo.vo.number.NumberPoolNextVO;
import com.qidiangk.smart.aster.pojo.vo.number.NumberPoolQueryVO;
import com.qidiangk.smart.aster.pojo.vo.number.NumberPoolRelAssignVO;
import com.qidiangk.smart.aster.pojo.vo.number.NumberPoolRelVO;
import top.jpower.core.dbs.service.BaseService;
import top.jpower.core.util.rsp.Pg;

import java.util.List;

/**
 * 号码池服务
 *
 * @author 心飞
 */
public interface ICallNumberPoolService extends BaseService<CallNumberPoolDO> {

    Pg<CallNumberPoolDO> page(NumberPoolQueryVO query);

    boolean create(CallNumberPoolDO pool);

    boolean updatePool(CallNumberPoolDO pool);

    /**
     * 删除号码池，同时清理号码关系
     */
    boolean delete(Long id);

    boolean changeEnabled(Long id, Boolean enabled);

    List<CallNumberPoolDO> listEnabled();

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
