package com.qidiangk.xfhj.aster.service;

import com.qidiangk.xfhj.aster.dbs.entity.dnc.CallDncDO;
import com.qidiangk.xfhj.aster.pojo.vo.dnc.DncQueryVO;
import com.qidiangk.xfhj.platform.dbs.service.BaseService;
import com.qidiangk.xfhj.platform.rsp.Pg;

/**
 * 禁呼名单服务
 *
 * @author 心飞
 */
public interface ICallDncService extends BaseService<CallDncDO> {

    Pg<CallDncDO> page(DncQueryVO query);

    boolean create(CallDncDO dnc);

    boolean updateDnc(CallDncDO dnc);

    boolean delete(Long id);

    boolean changeEnabled(Long id, Boolean enabled);

    /**
     * 号码是否命中禁呼名单（启用中的记录才算命中）
     * <p>入参允许带空格、横线、括号或前导 +，比对前统一转纯数字。
     *
     * @param phone 待校验号码
     * @return true=命中，应拦截
     */
    boolean isBlocked(String phone);
}
