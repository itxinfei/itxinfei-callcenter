package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.dbs.dao.intercept.mapper.CallInterceptLogMapper;
import com.itxinfei.callcenter.aster.dbs.entity.intercept.CallInterceptLogDO;
import com.itxinfei.callcenter.aster.constants.InterceptRuleEnum;
import com.itxinfei.callcenter.aster.pojo.vo.intercept.InterceptLogQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.intercept.InterceptLogVO;
import com.itxinfei.callcenter.aster.service.IInterceptLogService;
import com.itxinfei.callcenter.aster.service.guard.GuardContext;
import com.itxinfei.callcenter.aster.service.guard.GuardDecision;
import com.itxinfei.callcenter.aster.utils.PhoneUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 外呼拦截记录服务实现
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
public class InterceptLogServiceImpl extends BaseServiceImpl<CallInterceptLogMapper, CallInterceptLogDO>
        implements IInterceptLogService {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public void record(GuardContext context, GuardDecision decision) {
        if (decision.isAllowed()) {
            return;
        }
        try {
            CallInterceptLogDO row = new CallInterceptLogDO();
            // 逐行 set：父类 TenantEntity 的链式 setter 返回父类型，一路 chain 下来会丢子类方法
            row.setTenantCode(context.getTenantCode());
            row.setScene(context.getScene());
            row.setPhone(PhoneUtils.mask(context.getPhone()));
            row.setRuleType(decision.getRuleType());
            row.setRuleLevel(decision.getRuleLevel());
            row.setAllowed(Boolean.FALSE);
            row.setReason(decision.getReason());
            row.setOperator(context.getOperator());
            row.setTaskId(context.getTaskId());
            save(row);
        } catch (Exception e) {
            // 审计写入失败不能反过来把外呼拦死，只记日志
            log.error("[拦截记录] 写入失败 scene={} phone={} rule={}", context.getScene(),
                    PhoneUtils.mask(context.getPhone()), decision.getRuleType(), e);
        }
    }

    @Override
    public Pg<InterceptLogVO> page(InterceptLogQueryVO query) {
        InterceptLogQueryVO q = query == null ? new InterceptLogQueryVO() : query;
        LocalDateTime begin = parseDateTime(q.getBeginTime());
        LocalDateTime end = parseDateTime(q.getEndTime());
        InterceptRuleEnum rule = toRule(q.getRuleType());
        Pg<CallInterceptLogDO> pg = getMapper().pageAs(PaginationContext.page(), Wrappers.getQueryWrapper()
                        .like(CallInterceptLogDO::getPhone, q.getPhone(), Fc.isNotBlank(q.getPhone()))
                        .eq(CallInterceptLogDO::getScene, q.getScene(), Fc.isNotBlank(q.getScene()))
                        .eq(CallInterceptLogDO::getRuleType, rule, rule != null)
                        .eq(CallInterceptLogDO::getRuleLevel, q.getRuleLevel(), Fc.isNotBlank(q.getRuleLevel()))
                        .eq(CallInterceptLogDO::getTaskId, q.getTaskId(), !Fc.isNull(q.getTaskId()))
                        .ge(CallInterceptLogDO::getCreateTime, begin, begin != null)
                        .le(CallInterceptLogDO::getCreateTime, end, end != null)
                        .orderBy(CallInterceptLogDO::getCreateTime, false),
                CallInterceptLogDO.class);
        // DEC-17：出参只保留页面要用的列，基类内部字段（tenantCode/createOrg/deleteTime 等）不进响应
        return Pg.of(pg.getTotal(), pg.getList().stream().map(this::toVO).toList());
    }

    private InterceptLogVO toVO(CallInterceptLogDO row) {
        InterceptLogVO vo = new InterceptLogVO();
        BeanUtils.copyProperties(row, vo);
        return vo;
    }

    /** 规则值是枚举，前端传字符串；不认识的值按「不加该条件」处理，不报 500。 */
    private InterceptRuleEnum toRule(String value) {
        if (Fc.isBlank(value)) {
            return null;
        }
        for (InterceptRuleEnum item : InterceptRuleEnum.values()) {
            if (item.getValue().equalsIgnoreCase(value.trim())) {
                return item;
            }
        }
        return null;
    }

    /** 时间条件解析失败按「不加该条件」处理，避免前端传错格式直接把查询打成 500。 */
    private LocalDateTime parseDateTime(String text) {
        if (Fc.isBlank(text)) {
            return null;
        }
        try {
            return LocalDateTime.parse(text.trim(), DATE_TIME);
        } catch (Exception e) {
            log.warn("[拦截记录] 时间格式非法，忽略该条件：{}", text);
            return null;
        }
    }
}
