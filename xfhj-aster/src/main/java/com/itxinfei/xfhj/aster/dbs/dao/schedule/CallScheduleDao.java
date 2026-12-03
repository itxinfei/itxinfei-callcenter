package com.itxinfei.xfhj.aster.dbs.dao.schedule;

import com.itxinfei.xfhj.aster.constants.ScheduleTypeEnum;
import com.itxinfei.xfhj.aster.dbs.dao.schedule.mapper.CallScheduleMapper;
import com.itxinfei.xfhj.aster.dbs.entity.schedule.CallScheduleDO;
import com.itxinfei.xfhj.aster.pojo.vo.schedule.ScheduleQueryVO;
import org.springframework.stereotype.Repository;
import com.itxinfei.xfhj.platform.dbs.service.JpowerServiceImpl;
import com.itxinfei.xfhj.platform.dbs.page.PaginationContext;
import com.itxinfei.xfhj.platform.dbs.support.Wrappers;
import com.itxinfei.xfhj.platform.rsp.Pg;
import com.itxinfei.xfhj.platform.util.Fc;

import java.util.List;

/**
 * 日程 DAO
 *
 * @author 心飞
 */
@Repository
public class CallScheduleDao extends JpowerServiceImpl<CallScheduleMapper, CallScheduleDO> {

    public Pg<CallScheduleDO> page(ScheduleQueryVO query) {
        return getMapper().pageAs(PaginationContext.page(), Wrappers.getQueryWrapper()
                .like(CallScheduleDO::getName, query.getName(), Fc.isNotBlank(query.getName()))
                .eq(CallScheduleDO::getType, ScheduleTypeEnum.of(query.getType()), !Fc.isNull(query.getType()))
                .eq(CallScheduleDO::getEnabled, query.getEnabled(), !Fc.isNull(query.getEnabled()))
                .orderBy(CallScheduleDO::getLevel, false)
                .orderBy(CallScheduleDO::getCreateTime, false),
                CallScheduleDO.class);
    }

    /**
     * 名称是否已存在；excludeId 用于编辑时排除自身
     */
    public boolean existsName(String name, Long excludeId) {
        var wrapper = Wrappers.getQueryWrapper().eq(CallScheduleDO::getName, name);
        if (!Fc.isNull(excludeId)) {
            wrapper.ne(CallScheduleDO::getId, excludeId);
        }
        return super.getOne(wrapper) != null;
    }

    public List<CallScheduleDO> listEnabled() {
        return super.list(Wrappers.getQueryWrapper()
                .eq(CallScheduleDO::getEnabled, Boolean.TRUE)
                .orderBy(CallScheduleDO::getLevel, false)
                .orderBy(CallScheduleDO::getName, true));
    }
}
