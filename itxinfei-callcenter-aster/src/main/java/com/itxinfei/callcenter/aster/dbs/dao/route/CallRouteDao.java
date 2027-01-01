package com.itxinfei.callcenter.aster.dbs.dao.route;

import com.itxinfei.callcenter.aster.constants.CallRouteDirectionEnum;
import com.itxinfei.callcenter.aster.constants.CallRouteTargetEnum;
import com.itxinfei.callcenter.aster.dbs.dao.route.mapper.RouteMapper;
import com.itxinfei.callcenter.aster.dbs.entity.route.CallRouteDO;
import com.itxinfei.callcenter.aster.pojo.vo.route.RouteQueryVO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.List;

/**
 * 路由 DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository("routeCallRouteDao")
public class CallRouteDao extends CallcenterCrudService<RouteMapper, CallRouteDO> {

    public Pg<CallRouteDO> page(RouteQueryVO query) {
        return getMapper().pageAs(PaginationContext.page(), Wrappers.getQueryWrapper()
                .like(CallRouteDO::getName, query.getName(), Fc.isNotBlank(query.getName()))
                .like(CallRouteDO::getRouteNum, query.getRouteNum(), Fc.isNotBlank(query.getRouteNum()))
                .eq(CallRouteDO::getType, CallRouteDirectionEnum.of(query.getType()), !Fc.isNull(query.getType()))
                .eq(CallRouteDO::getRouteType, CallRouteTargetEnum.of(query.getRouteType()), !Fc.isNull(query.getRouteType()))
                .eq(CallRouteDO::getEnabled, query.getEnabled(), !Fc.isNull(query.getEnabled()))
                .orderBy(CallRouteDO::getLevel, false)
                .orderBy(CallRouteDO::getCreateTime, false),
                CallRouteDO.class);
    }

    public boolean existsName(String name, Long excludeId) {
        var wrapper = Wrappers.getQueryWrapper().eq(CallRouteDO::getName, name);
        if (!Fc.isNull(excludeId)) {
            wrapper.ne(CallRouteDO::getId, excludeId);
        }
        return super.getOne(wrapper) != null;
    }

    /**
     * 取某方向下启用的路由，按优先级从高到低；匹配与日程判断在 Service 层完成
     */
    public List<CallRouteDO> listActive(CallRouteDirectionEnum direction) {
        return super.list(Wrappers.getQueryWrapper()
                .eq(CallRouteDO::getType, direction)
                .eq(CallRouteDO::getEnabled, Boolean.TRUE)
                .orderBy(CallRouteDO::getLevel, false)
                .orderBy(CallRouteDO::getId, true));
    }

    /**
     * 是否有路由把目标指向指定中继端点，用于阻止删除仍在用的中继
     */
    public boolean existsOutboundTarget(String endpoint) {
        if (Fc.isBlank(endpoint)) {
            return false;
        }
        return super.exists(Wrappers.getQueryWrapper()
                .eq(CallRouteDO::getRouteType, CallRouteTargetEnum.OUTBOUND)
                .eq(CallRouteDO::getRouteValue, endpoint));
    }

    /**
     * 是否有路由指向指定坐席、技能组或语音文件，用于阻止删除仍被引用的对象
     */
    public boolean existsTarget(CallRouteTargetEnum routeType, Long targetId) {
        if (Fc.isNull(routeType) || Fc.isNull(targetId)) {
            return false;
        }
        return super.exists(Wrappers.getQueryWrapper()
                .eq(CallRouteDO::getRouteType, routeType)
                .eq(CallRouteDO::getRouteValue, String.valueOf(targetId)));
    }

    /**
     * 是否有路由引用了指定日程
     */
    public boolean existsSchedule(Long scheduleId) {
        if (Fc.isNull(scheduleId)) {
            return false;
        }
        return super.exists(Wrappers.getQueryWrapper().eq(CallRouteDO::getScheduleId, scheduleId));
    }
}
