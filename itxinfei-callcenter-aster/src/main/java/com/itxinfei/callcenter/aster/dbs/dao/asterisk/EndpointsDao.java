package com.itxinfei.callcenter.aster.dbs.dao.asterisk;

import com.mybatisflex.core.tenant.TenantManager;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.aster.constants.EndpointsTypeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.mapper.EndpointsMapper;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.EndpointsDO;
import com.itxinfei.callcenter.aster.pojo.vo.home.NameSelectVO;

import java.util.List;

import static com.itxinfei.callcenter.aster.dbs.entity.asterisk.table.EndpointsDOTableDef.ENDPOINTS_DO;

/**
 *  Dao
 *
 * @author itxinfei
 */
@Repository
public class EndpointsDao extends CallcenterCrudService<EndpointsMapper, EndpointsDO> {
    public List<NameSelectVO> listName() {
        return super.listAs(Wrappers.getQueryWrapper()
                .select(ENDPOINTS_DO.ID.as(NameSelectVO::getName), ENDPOINTS_DO.CALLERID.as(NameSelectVO::getShowName))
                .eq(EndpointsDO::getBusinessType, EndpointsTypeEnum.LINE.getName()), NameSelectVO.class);
    }

    public boolean existEndpoint(String endpointId) {
        return TenantManager.withoutTenantCondition(() -> super.exists(Wrappers.getQueryWrapper().eq(EndpointsDO::getId, endpointId)));
    }

    public String getLimit1Line() {
        return super.getObjAs(Wrappers.getQueryWrapper()
                .from(ENDPOINTS_DO)
                .select(EndpointsDO::getId)
                .eq(EndpointsDO::getBusinessType, EndpointsTypeEnum.LINE.getName())
                .orderBy(EndpointsDO::getCreateTime)
                .asc()
                .limit(1), String.class);
    }
}
