package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.route.CallRouteDO;
import com.itxinfei.callcenter.aster.pojo.vo.route.RouteQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.route.RouteVO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;

/**
 * 号码路由服务
 *
 * @author itxinfei（心飞为你飞）
 */
public interface ICallRouteService extends BaseService<CallRouteDO> {

    Pg<RouteVO> page(RouteQueryVO query);

    /**
     * 路由详情出参；不存在直接抛业务异常
     */
    RouteVO detail(Long id);

    boolean create(CallRouteDO route);

    boolean updateRoute(CallRouteDO route);

    boolean delete(Long id);

    boolean changeEnabled(Long id, Boolean enabled);

    /**
     * 按号码与方向匹配路由的出参形态；无命中返回 null
     *
     * @param number    主叫或被叫号码
     * @param direction 1 呼入 2 呼出
     */
    RouteVO matchRoute(String number, Integer direction);

    /**
     * 按号码与方向匹配路由的实体形态，供呼叫入口选路等内部链路使用，不对外。
     * 无命中返回 null
     *
     * @param number    主叫或被叫号码
     * @param direction 1 呼入 2 呼出
     */
    CallRouteDO match(String number, Integer direction);
}
