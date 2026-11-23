package com.qidiangk.smart.aster.service;

import com.qidiangk.smart.aster.dbs.entity.number.CallDidDO;
import com.qidiangk.smart.aster.pojo.vo.number.DidQueryVO;
import top.jpower.core.dbs.service.BaseService;
import top.jpower.core.util.rsp.Pg;

/**
 * 呼入 DID 归属服务
 *
 * @author 心飞
 */
public interface ICallDidService extends BaseService<CallDidDO> {

    Pg<CallDidDO> page(DidQueryVO query);

    boolean create(CallDidDO did);

    boolean updateDid(CallDidDO did);

    boolean delete(Long id);

    boolean changeEnabled(Long id, Boolean enabled);
}
