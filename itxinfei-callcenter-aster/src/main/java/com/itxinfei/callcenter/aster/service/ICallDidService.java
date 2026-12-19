package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.number.CallDidDO;
import com.itxinfei.callcenter.aster.pojo.vo.number.DidQueryVO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;

/**
 * 呼入 DID 归属服务
 *
 * @author itxinfei
 */
public interface ICallDidService extends BaseService<CallDidDO> {

    Pg<CallDidDO> page(DidQueryVO query);

    boolean create(CallDidDO did);

    boolean updateDid(CallDidDO did);

    boolean delete(Long id);

    boolean changeEnabled(Long id, Boolean enabled);
}
