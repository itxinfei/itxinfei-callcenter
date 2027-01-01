package com.itxinfei.callcenter.aster.dbs.dao.eval;

import com.itxinfei.callcenter.aster.dbs.dao.eval.mapper.ServiceEvalSettingMapper;
import com.itxinfei.callcenter.aster.dbs.entity.eval.ServiceEvalSettingDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.util.Fc;

/**
 * 服务评价设置 DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class ServiceEvalSettingDao extends CallcenterCrudService<ServiceEvalSettingMapper, ServiceEvalSettingDO> {

    /**
     * 取当前租户启用中的设置；没有就返回 null，调用方按"不评价"处理。
     * 一个租户只保留一条有效配置，多条时取最新的一条，避免历史配置复活。
     */
    public ServiceEvalSettingDO getEnabled(String tenantCode) {
        var wrapper = Wrappers.getQueryWrapper().eq(ServiceEvalSettingDO::getEnabled, Boolean.TRUE);
        if (Fc.isNotBlank(tenantCode)) {
            wrapper.eq(ServiceEvalSettingDO::getTenantCode, tenantCode);
        }
        wrapper.orderBy(ServiceEvalSettingDO::getCreateTime, false);
        return super.getOne(wrapper);
    }
}
