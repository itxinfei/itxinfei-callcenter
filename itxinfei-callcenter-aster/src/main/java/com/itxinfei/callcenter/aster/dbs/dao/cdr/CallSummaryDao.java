package com.itxinfei.callcenter.aster.dbs.dao.cdr;

import cn.hutool.core.util.StrUtil;
import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.mapper.CallSummaryMapper;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallSummaryDO;
import com.itxinfei.callcenter.aster.pojo.vo.summary.SummaryListVO;
import com.itxinfei.callcenter.aster.pojo.vo.summary.SummaryQueryVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantBroker;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * AI 通话摘要 DAO。列表页要带号码/时间，摘要表没有这两列，
 * 号码条件与补字段都走 call_info，避免为列表再冗余一份。
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
@RequiredArgsConstructor
public class CallSummaryDao extends CallcenterCrudService<CallSummaryMapper, CallSummaryDO> {

    /**
     * 号码反查通话ID时的最大条数，防模糊匹配出全表把 IN 撑爆
     */
    private static final int PHONE_MATCH_LIMIT = 2000;

    private final CallInfoDao callInfoDao;

    public Pg<SummaryListVO> page(SummaryQueryVO query) {
        QueryWrapper wrapper = Wrappers.getQueryWrapper()
                .eq(CallSummaryDO::getCallId, query.getCallId(), !Fc.isNull(query.getCallId()))
                .eq(CallSummaryDO::getIntentLevel, query.getIntentLevel(),
                        Fc.isNotBlank(query.getIntentLevel()));
        if (Fc.isNotBlank(query.getPhone())) {
            List<Long> callIds = TenantBroker.applyAs(StrUtil.blankToDefault(currentTenant(), "000000"),
                    tenant -> callInfoDao.list(
                            Wrappers.getQueryWrapper().select(CallInfoDO::getId)
                                    .like(CallInfoDO::getPhone, query.getPhone())
                                    .limit(PHONE_MATCH_LIMIT))
                            .stream().map(CallInfoDO::getId).toList());
            if (callIds.isEmpty()) {
                return Pg.of(0, List.of());
            }
            wrapper.in(CallSummaryDO::getCallId, callIds);
        }
        wrapper.orderBy(CallSummaryDO::getCreateTime, false);
        Pg<CallSummaryDO> pg = getMapper().pageAs(PaginationContext.page(), wrapper, CallSummaryDO.class);
        if (pg.getTotal() == 0) {
            return Pg.of(0, List.of());
        }
        List<Long> pageCallIds = pg.getList().stream().map(CallSummaryDO::getCallId).toList();
        String tenantCode = StrUtil.blankToDefault(pg.getList().get(0).getTenantCode(), "000000");
        Map<Long, CallInfoDO> callMap = TenantBroker.applyAs(tenantCode,
                tenant -> callInfoDao.list(Wrappers.getQueryWrapper().in(CallInfoDO::getId, pageCallIds))
                        .stream().collect(Collectors.toMap(CallInfoDO::getId, Function.identity(), (a, b) -> a)));
        List<SummaryListVO> rows = pg.getList().stream().map(summary -> {
            SummaryListVO row = new SummaryListVO();
            row.setId(summary.getId());
            row.setCallId(summary.getCallId());
            row.setIntentLevel(summary.getIntentLevel());
            row.setIntentLabel(summary.getIntentLabel());
            row.setSummary(summary.getSummary());
            row.setModelName(summary.getModelName());
            row.setCreateTime(summary.getCreateTime());
            CallInfoDO call = callMap.get(summary.getCallId());
            if (call != null) {
                row.setPhone(call.getPhone());
                row.setLinkedId(call.getLinkedId());
                row.setCallTime(call.getCallTime());
            }
            return row;
        }).toList();
        return Pg.of(pg.getTotal(), rows);
    }

    /**
     * 按通话ID取摘要（详情/重新生成用）
     */
    public CallSummaryDO getByCallId(Long callId) {
        return super.getOne(Wrappers.getQueryWrapper().eq(CallSummaryDO::getCallId, callId));
    }

    /**
     * 复活该通话已逻辑删除的摘要历史行，返回受影响行数。
     * <p>唯一键 uk_itxinfei-callcenter_summary_call 不含 delete_time：删过再重新生成时，
     * 存在性查询过滤了已删行会误判为「不存在」而 insert 撞键。</p>
     */
    public int reviveDeleted(Long callId) {
        return getMapper().reviveDeleted(callId);
    }

    private String currentTenant() {
        return com.itxinfei.callcenter.platform.dbs.tenant.TenantContextHolder.getTenantCode();
    }
}
