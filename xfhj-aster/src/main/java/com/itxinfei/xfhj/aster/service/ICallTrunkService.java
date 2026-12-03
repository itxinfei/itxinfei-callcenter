package com.itxinfei.xfhj.aster.service;

import com.itxinfei.xfhj.aster.dbs.entity.trunk.CallTrunkDO;
import com.itxinfei.xfhj.aster.pojo.vo.trunk.TrunkQueryVO;
import com.itxinfei.xfhj.platform.dbs.service.BaseService;
import com.itxinfei.xfhj.platform.rsp.Pg;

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
