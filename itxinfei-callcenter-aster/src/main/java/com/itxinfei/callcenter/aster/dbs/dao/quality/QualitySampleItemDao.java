package com.itxinfei.callcenter.aster.dbs.dao.quality;

import cn.hutool.core.util.StrUtil;
import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.dao.quality.mapper.QualitySampleItemMapper;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.quality.QualityInspectDO;
import com.itxinfei.callcenter.aster.dbs.entity.quality.QualitySampleItemDO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.SampleItemVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantBroker;
import com.itxinfei.callcenter.platform.rsp.Pg;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 质检抽检明细 DAO。明细分页要带号码与分数，同摘要口径：先分页再批量补字段。
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
@RequiredArgsConstructor
public class QualitySampleItemDao extends CallcenterCrudService<QualitySampleItemMapper, QualitySampleItemDO> {

    private final CallInfoDao callInfoDao;
    private final QualityInspectDao qualityInspectDao;

    public Pg<SampleItemVO> pageItems(Long sampleId) {
        QueryWrapper wrapper = Wrappers.getQueryWrapper()
                .eq(QualitySampleItemDO::getSampleId, sampleId)
                .orderBy(QualitySampleItemDO::getId, true);
        Pg<QualitySampleItemDO> pg = getMapper().pageAs(PaginationContext.page(), wrapper,
                QualitySampleItemDO.class);
        if (pg.getTotal() == 0) {
            return Pg.of(0, List.of());
        }
        String tenantCode = StrUtil.blankToDefault(pg.getList().get(0).getTenantCode(), "000000");
        List<Long> callIds = pg.getList().stream().map(QualitySampleItemDO::getCallId).toList();
        List<Long> inspectIds = pg.getList().stream().map(QualitySampleItemDO::getInspectId)
                .filter(id -> id != null && id > 0).distinct().toList();
        Map<Long, CallInfoDO> callMap = TenantBroker.applyAs(tenantCode,
                tenant -> callInfoDao.list(Wrappers.getQueryWrapper().in(CallInfoDO::getId, callIds)))
                .stream().collect(Collectors.toMap(CallInfoDO::getId, Function.identity(), (a, b) -> a));
        Map<Long, QualityInspectDO> inspectMap = inspectIds.isEmpty() ? Map.of()
                : TenantBroker.applyAs(tenantCode,
                        tenant -> qualityInspectDao.list(
                                Wrappers.getQueryWrapper().in(QualityInspectDO::getId, inspectIds)))
                .stream().collect(Collectors.toMap(QualityInspectDO::getId, Function.identity(), (a, b) -> a));
        List<SampleItemVO> rows = pg.getList().stream().map(item -> {
            SampleItemVO row = new SampleItemVO();
            row.setId(item.getId());
            row.setSampleId(item.getSampleId());
            row.setCallId(item.getCallId());
            row.setInspectId(item.getInspectId());
            row.setStatus(item.getStatus());
            row.setReviewer(item.getReviewer());
            row.setReviewTime(item.getReviewTime());
            row.setReviewComment(item.getReviewComment());
            CallInfoDO call = callMap.get(item.getCallId());
            if (call != null) {
                row.setPhone(call.getPhone());
                row.setCallTime(call.getCallTime());
            }
            QualityInspectDO inspect = item.getInspectId() == null ? null : inspectMap.get(item.getInspectId());
            if (inspect != null) {
                row.setTotalScore(inspect.getTotalScore());
                row.setLevel(inspect.getLevel());
            }
            return row;
        }).toList();
        return Pg.of(pg.getTotal(), rows);
    }

    /**
     * 同一任务内一条通话只出现一次（唯一键兜底之外的预检）
     */
    public boolean existsBySampleAndCall(Long sampleId, Long callId) {
        return super.getOne(Wrappers.getQueryWrapper()
                .eq(QualitySampleItemDO::getSampleId, sampleId)
                .eq(QualitySampleItemDO::getCallId, callId)) != null;
    }
}
