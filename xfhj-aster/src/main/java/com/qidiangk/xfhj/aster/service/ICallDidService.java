package com.qidiangk.xfhj.aster.service;

import com.qidiangk.xfhj.aster.dbs.entity.number.CallDidDO;
import com.qidiangk.xfhj.aster.pojo.vo.number.DidQueryVO;
import com.qidiangk.xfhj.platform.dbs.service.BaseService;
import com.qidiangk.xfhj.platform.rsp.Pg;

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
