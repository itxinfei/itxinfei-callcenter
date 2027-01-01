package com.itxinfei.callcenter.aster.dbs.dao.asterisk;

import com.mybatisflex.core.tenant.TenantManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.aster.dbs.dao.asterisk.mapper.AsteriskCdrMapper;
import com.itxinfei.callcenter.aster.dbs.entity.asterisk.AsteriskCdrDO;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * Asterisk CDR 只读 DAO。
 * <p>
 * cdr 表没有主键、没有 {@code create_time}/{@code delete_time} 等公共列，实体不能继承
 * {@code BaseEntity}，因此不复用 {@code CallcenterCrudService}，直接走 Mapper。多租户插件仍会往 SQL 上拼
 * tenant_code，查询统一包 {@link TenantManager#withoutTenantCondition}（同 {@code EndpointsDao.existEndpoint}）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
@RequiredArgsConstructor
public class AsteriskCdrDao {

    private final AsteriskCdrMapper mapper;

    /** 回捞扫描的 dialplan context：坐席侧发起的呼叫 */
    public static final List<String> SEED_CONTEXTS = List.of("from-internal", "outbound-dialer");

    /**
     * 滚动窗口内的种子话单腿（from-internal / outbound-dialer），按 linkedid、uniqueid 升序。
     * <p>种子只用来定位"哪几通电话需要看"，同一通经常还有 conf-enter / hold-* 等其它 context 的腿，
     * 主段与转接段的完整判定要再调 {@link #listByKeys(Collection)}。</p>
     *
     * @param from 窗口开始（含）
     * @param to   窗口结束（含）
     */
    public List<AsteriskCdrDO> listSeeds(Date from, Date to) {
        return listBySeedContexts(from, to, SEED_CONTEXTS);
    }

    /**
     * 按组键（linkedid，为空时用 uniqueid）回查整通电话的全部话单腿，不限 context。
     * <p>同一通里非坐席 context 的腿（如 itxinfei-callcenter-conf-enter）也在这里补齐，避免主段取到副腿。</p>
     *
     * @param keys 组键集合，超过 500 个直接放弃（窗口异常放大时保护数据库）
     */
    public List<AsteriskCdrDO> listByKeys(Collection<String> keys) {
        if (Fc.isEmpty(keys)) {
            return Collections.emptyList();
        }
        if (keys.size() > 500) {
            throw new IllegalStateException("[CdrRecovery] 组键过多，放弃本轮回查：keys=" + keys.size());
        }
        return TenantManager.withoutTenantCondition(() -> {
            // 同一通可能既有 linkedid 相同的腿，也有 linkedid 缺失只能靠 uniqueid 认组的腿；
            // 拆两条 IN 查询再按 uniqueid 去重合并，避开嵌套 OR 的条件构造
            Map<String, AsteriskCdrDO> merged = new java.util.LinkedHashMap<>();
            mapper.selectListByQuery(Wrappers.getQueryWrapper()
                            .in(AsteriskCdrDO::getLinkedId, keys))
                    .forEach(r -> merged.putIfAbsent(r.getUniqueId(), r));
            mapper.selectListByQuery(Wrappers.getQueryWrapper()
                            .in(AsteriskCdrDO::getUniqueId, keys))
                    .forEach(r -> merged.putIfAbsent(r.getUniqueId(), r));
            List<AsteriskCdrDO> rows = new java.util.ArrayList<>(merged.values());
            rows.sort(java.util.Comparator.comparing(AsteriskCdrDO::getLinkedId,
                    java.util.Comparator.nullsLast(String::compareTo))
                    .thenComparing(AsteriskCdrDO::getUniqueId));
            return rows;
        });
    }

    /**
     * 指定 context 白名单的窗口查询，供测试/扩展使用。
     */
    public List<AsteriskCdrDO> listBySeedContexts(Date from, Date to, Collection<String> contexts) {
        return TenantManager.withoutTenantCondition(() -> mapper.selectListByQuery(Wrappers.getQueryWrapper()
                .ge(AsteriskCdrDO::getStart, from)
                .le(AsteriskCdrDO::getStart, to)
                .in(AsteriskCdrDO::getDcontext, contexts)
                .orderBy(AsteriskCdrDO::getLinkedId).asc()
                .orderBy(AsteriskCdrDO::getUniqueId).asc()));
    }
}
