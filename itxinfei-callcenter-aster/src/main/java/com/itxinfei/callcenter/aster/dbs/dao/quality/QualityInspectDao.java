package com.itxinfei.callcenter.aster.dbs.dao.quality;

import com.itxinfei.callcenter.aster.dbs.dao.quality.mapper.QualityInspectMapper;
import com.itxinfei.callcenter.aster.dbs.entity.quality.QualityInspectDO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.QualityInspectQueryVO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.support.BaseDaoWrapper;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

/**
 * 录音质检 Dao
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class QualityInspectDao extends CallcenterCrudService<QualityInspectMapper, QualityInspectDO>
        implements BaseDaoWrapper<QualityInspectDO> {

    /**
     * 质检分页：按通话、分机、等级、质检人筛选
     *
     * @param query 查询条件
     * @return 分页列表
     **/
    public Pg<QualityInspectDO> page(QualityInspectQueryVO query) {
        return getMapper().pageAs(PaginationContext.page(),
                Wrappers.getQueryWrapper()
                        .eq(QualityInspectDO::getCallId, query.getCallId(), !Fc.isNull(query.getCallId()))
                        .eq(QualityInspectDO::getExtension, query.getExtension(), Fc.isNotBlank(query.getExtension()))
                        .eq(QualityInspectDO::getLevel, query.getLevel(), !Fc.isNull(query.getLevel()))
                        .like(QualityInspectDO::getInspector, query.getInspector(), Fc.isNotBlank(query.getInspector()))
                        .orderBy(QualityInspectDO::getCreateTime).desc(), QualityInspectDO.class);
    }
}
