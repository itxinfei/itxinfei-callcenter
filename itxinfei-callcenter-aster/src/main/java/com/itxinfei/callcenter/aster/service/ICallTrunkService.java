package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.trunk.CallTrunkDO;
import com.itxinfei.callcenter.aster.pojo.vo.trunk.TrunkQueryVO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;

import java.util.List;

/**
 * 线路中继服务
 *
 * @author itxinfei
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
