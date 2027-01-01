package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.trunk.CallTrunkDO;
import com.itxinfei.callcenter.aster.pojo.vo.trunk.TrunkQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.trunk.TrunkVO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;

import java.util.List;

/**
 * 线路中继服务
 *
 * @author itxinfei（心飞为你飞）
 */
public interface ICallTrunkService extends BaseService<CallTrunkDO> {

    Pg<TrunkVO> page(TrunkQueryVO query);

    List<TrunkVO> listEnabled();

    /** 详情出参只带业务字段与派生端点，基类内部口径不外泄 */
    TrunkVO detail(Long id);

    boolean create(CallTrunkDO trunk);

    boolean updateTrunk(CallTrunkDO trunk);

    boolean delete(Long id);

    boolean changeEnabled(Long id, Boolean enabled);

    /**
     * 手动把当前配置重推到 Asterisk
     */
    boolean syncToAsterisk(Long id);
}
