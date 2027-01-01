package com.itxinfei.callcenter.aster.dbs.dao.eval;

import com.itxinfei.callcenter.aster.dbs.dao.eval.mapper.ServiceEvalRecordMapper;
import com.itxinfei.callcenter.aster.dbs.entity.eval.ServiceEvalRecordDO;
import com.itxinfei.callcenter.aster.pojo.vo.eval.ServiceEvalQueryVO;
import com.mybatisflex.core.query.QueryWrapper;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.time.LocalDateTime;

/**
 * 服务评价记录 DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class ServiceEvalRecordDao extends CallcenterCrudService<ServiceEvalRecordMapper, ServiceEvalRecordDO> {

    /** 评价明细逐条可查：客户按键的原始键位与分值是唯一证据，按创建时间倒序 */
    public Pg<ServiceEvalRecordDO> page(ServiceEvalQueryVO query, LocalDateTime begin, LocalDateTime end) {
        return getMapper().pageAs(PaginationContext.page(), buildWrapper(query, begin, end), ServiceEvalRecordDO.class);
    }

    private QueryWrapper buildWrapper(ServiceEvalQueryVO query, LocalDateTime begin, LocalDateTime end) {
        return Wrappers.getQueryWrapper()
                .like(ServiceEvalRecordDO::getPhone, query.getPhone(), Fc.isNotBlank(query.getPhone()))
                .like(ServiceEvalRecordDO::getExtension, query.getExtension(),
                        Fc.isNotBlank(query.getExtension()))
                .ge(ServiceEvalRecordDO::getScore, query.getScoreMin(), !Fc.isNull(query.getScoreMin()))
                .le(ServiceEvalRecordDO::getScore, query.getScoreMax(), !Fc.isNull(query.getScoreMax()))
                .eq(ServiceEvalRecordDO::getEvaluated, query.getEvaluated(),
                        !Fc.isNull(query.getEvaluated()))
                .ge(ServiceEvalRecordDO::getCreateTime, begin, !Fc.isNull(begin))
                .le(ServiceEvalRecordDO::getCreateTime, end, !Fc.isNull(end))
                .orderBy(ServiceEvalRecordDO::getId, false);
    }
}
