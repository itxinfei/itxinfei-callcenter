package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.number.CallDidDO;
import com.itxinfei.callcenter.aster.pojo.vo.number.DidQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.number.DidVO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;

/**
 * 呼入 DID 归属服务
 *
 * @author itxinfei（心飞为你飞）
 */
public interface ICallDidService extends BaseService<CallDidDO> {

    Pg<DidVO> page(DidQueryVO query);

    /** 详情出参只带业务字段，基类内部口径不外泄 */
    DidVO detail(Long id);

    boolean create(CallDidDO did);

    boolean updateDid(CallDidDO did);

    boolean delete(Long id);

    boolean changeEnabled(Long id, Boolean enabled);
}
