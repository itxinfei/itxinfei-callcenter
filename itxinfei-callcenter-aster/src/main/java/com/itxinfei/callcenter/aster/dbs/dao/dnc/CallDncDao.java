package com.itxinfei.callcenter.aster.dbs.dao.dnc;

import com.itxinfei.callcenter.aster.dbs.dao.dnc.mapper.CallDncMapper;
import com.itxinfei.callcenter.aster.dbs.entity.dnc.CallDncDO;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncQueryVO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 禁呼名单 DAO
 *
 * @author itxinfei
 */
@Repository
public class CallDncDao extends CallcenterCrudService<CallDncMapper, CallDncDO> {

    public Pg<CallDncDO> page(DncQueryVO query) {
        return getMapper().pageAs(PaginationContext.page(), Wrappers.getQueryWrapper()
                .like(CallDncDO::getPhone, query.getPhone(), Fc.isNotBlank(query.getPhone()))
                .eq(CallDncDO::getSource, query.getSource(), !Fc.isNull(query.getSource()))
                .eq(CallDncDO::getEnabled, query.getEnabled(), !Fc.isNull(query.getEnabled()))
                .orderBy(CallDncDO::getCreateTime, false),
                CallDncDO.class);
    }

    /**
     * 号码是否已存在；excludeId 用于编辑时排除自身
     */
    public boolean existsPhone(String phone, Long excludeId) {
        var wrapper = Wrappers.getQueryWrapper().eq(CallDncDO::getPhone, phone);
        if (!Fc.isNull(excludeId)) {
            wrapper.ne(CallDncDO::getId, excludeId);
        }
        return super.getOne(wrapper) != null;
    }

    /**
     * 命中校验专用：只看启用中的名单，停用的号码不拦截外呼
     */
    public boolean existsEnabledPhone(String phone) {
        return super.getOne(Wrappers.getQueryWrapper()
                .eq(CallDncDO::getPhone, phone)
                .eq(CallDncDO::getEnabled, Boolean.TRUE)) != null;
    }

    /**
     * 批量查启用中的禁呼号码（导入预检用）：一次 in 查询代替逐条 existsEnabledPhone，
     * 避免单次最多 5000 个号码打 5000 次 SQL。返回值已归一化为库内存储口径（纯数字）。
     */
    public Set<String> listEnabledPhones(Collection<String> phones) {
        if (phones == null || phones.isEmpty()) {
            return Set.of();
        }
        return super.list(Wrappers.getQueryWrapper()
                        .select(CallDncDO::getPhone)
                        .in(CallDncDO::getPhone, phones)
                        .eq(CallDncDO::getEnabled, Boolean.TRUE))
                .stream()
                .map(CallDncDO::getPhone)
                .filter(Fc::isNotBlank)
                .collect(Collectors.toSet());
    }

    /**
     * 批量查已存在的号码（导入去重用）：不看启用状态。
     * <p>名单里已有就跳过，让用户用「编辑」去改状态，而不是插一条重复号码。</p>
     */
    public Set<String> listExistingPhones(Collection<String> phones) {
        if (phones == null || phones.isEmpty()) {
            return Set.of();
        }
        return super.list(Wrappers.getQueryWrapper()
                        .select(CallDncDO::getPhone)
                        .in(CallDncDO::getPhone, phones))
                .stream()
                .map(CallDncDO::getPhone)
                .filter(Fc::isNotBlank)
                .collect(Collectors.toSet());
    }
}
