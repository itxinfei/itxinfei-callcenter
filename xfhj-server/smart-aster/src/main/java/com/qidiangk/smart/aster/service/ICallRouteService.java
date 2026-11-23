package com.qidiangk.smart.aster.service;

import com.qidiangk.smart.aster.dbs.entity.route.CallRouteDO;
import com.qidiangk.smart.aster.pojo.vo.route.RouteQueryVO;
import top.jpower.core.dbs.service.BaseService;
import top.jpower.core.util.rsp.Pg;

/**
 * 号码路由服务
 *
 * @author 心飞
 */
public interface ICallRouteService extends BaseService<CallRouteDO> {

    Pg<CallRouteDO> page(RouteQueryVO query);

    boolean create(CallRouteDO route);

    boolean updateRoute(CallRouteDO route);

    boolean delete(Long id);

    boolean changeEnabled(Long id, Boolean enabled);

    /**
     * 按号码与方向匹配路由；无命中返回 null
     *
     * @param number    主叫或被叫号码
     * @param direction 1 呼入 2 呼出
     */
    CallRouteDO match(String number, Integer direction);
}
