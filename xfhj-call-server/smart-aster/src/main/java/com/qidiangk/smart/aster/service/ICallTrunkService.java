package com.qidiangk.smart.aster.service;

import com.qidiangk.smart.aster.dbs.entity.trunk.CallTrunkDO;
import com.qidiangk.smart.aster.pojo.vo.trunk.TrunkQueryVO;
import top.jpower.core.dbs.service.BaseService;
import top.jpower.core.util.rsp.Pg;

import java.util.List;

/**
 * 线路中继服务
 *
 * @author 心飞
 */
public interface ICallTrunkService extends BaseService<CallTrunkDO> {

    Pg<CallTrunkDO> page(TrunkQueryVO query);

    List<CallTrunkDO> listEnabled();

    boolean create(CallTrunkDO trunk);

    boolean updateTrunk(CallTrunkDO trunk);

    boolean delete(Long id);

    boolean changeEnabled(Long id, Boolean enabled);

    /**
     * 手动把当前配置重推到 Asterisk
     */
    boolean syncToAsterisk(Long id);
}
