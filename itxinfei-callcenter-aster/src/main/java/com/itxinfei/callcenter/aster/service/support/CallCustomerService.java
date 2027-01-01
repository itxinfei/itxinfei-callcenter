package com.itxinfei.callcenter.aster.service.support;

import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.row.Row;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.dao.customer.CallCustomerDao;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.customer.CallCustomerDO;
import com.itxinfei.callcenter.aster.pojo.vo.customer.CustomerVO;
import com.itxinfei.callcenter.aster.utils.PhoneMasker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 客户档案：按号码建档、查档。
 *
 * <p>接口只出脱敏号码。全号留在库里，谁要拨号由后端自己去取，
 * 这样即便页面被人截图，也不会把客户通讯录泄出去。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallCustomerService {

    public static final int LEVEL_NORMAL = 1;
    public static final int LEVEL_IMPORTANT = 2;
    public static final int LEVEL_VIP = 3;

    /** 来源：手动建档 */
    public static final int SOURCE_MANUAL = 1;
    /** 来源：接通后自动建档 */
    public static final int SOURCE_AUTO = 2;

    private final CallCustomerDao customerDao;
    private final CallInfoDao callInfoDao;

    /**
     * 分页查询。keyword 同时匹配姓名、公司、号码片段。
     */
    public Pg<CustomerVO> page(String keyword, Integer level) {
        var wrapper = Wrappers.getQueryWrapper();
        if (Fc.isNotBlank(keyword)) {
            String like = "%" + keyword.trim() + "%";
            wrapper.and("(name like ? or company like ? or phone like ? or tags like ?)",
                    like, like, like, like);
        }
        wrapper.eq(CallCustomerDO::getLevel, level, !Fc.isNull(level));
        wrapper.orderBy(CallCustomerDO::getUpdateTime, false).orderBy(CallCustomerDO::getId, false);

        Pg<CallCustomerDO> raw = customerDao.getMapper()
                .pageAs(PaginationContext.page(), wrapper, CallCustomerDO.class);
        List<CallCustomerDO> entities = raw.getList() == null ? new ArrayList<>() : raw.getList();
        List<CustomerVO> list = new ArrayList<>();
        for (CallCustomerDO item : entities) {
            list.add(toVO(item));
        }
        fillCallStats(entities, list);
        return Pg.of(raw.getTotal(), list);
    }

    /**
     * 建档。同一号码重复提交视为更新已有档案，避免坐席连点两次存出两条。
     */
    public CustomerVO save(CallCustomerDO form, Long operator) {
        validPhone(form);
        CallCustomerDO exist = getByPhone(form.getPhone());
        if (exist != null) {
            merge(exist, form);
            exist.setUpdateUser(operator);
            customerDao.updateById(exist);
            return toVO(exist);
        }
        form.setLevel(Fc.isNull(form.getLevel()) ? LEVEL_NORMAL : form.getLevel());
        form.setSource(SOURCE_MANUAL);
        form.setCreateUser(operator);
        customerDao.save(form);
        return toVO(form);
    }

    /**
     * 按 ID 更新。改了号码要重新查重，不然两个客户能共用一个号。
     */
    public CustomerVO update(CallCustomerDO form, Long operator) {
        // D-T12-02：业务校验统一 CallcenterException（Business=300），不再落 500「系统繁忙」
        CallcenterAssert.isTrue(form != null && Fc.notNull(form.getId()),
                CallcenterError.Business, "客户ID不能为空");
        CallCustomerDO entity = customerDao.getById(form.getId());
        CallcenterAssert.notNull(entity, CallcenterError.Business, "客户档案不存在");
        if (Fc.isNotBlank(form.getPhone()) && !form.getPhone().equals(entity.getPhone())) {
            validPhone(form);
            CallcenterAssert.isNull(getByPhone(form.getPhone()), CallcenterError.Business,
                    "该号码已有档案，不能重复建档");
        }
        merge(entity, form);
        entity.setUpdateUser(operator);
        customerDao.updateById(entity);
        return toVO(entity);
    }

    public boolean remove(Long id) {
        return id != null && customerDao.removeById(id);
    }

    /**
     * 按全号查档案，给弹屏用。返回 null 表示是陌生号码。
     */
    public CallCustomerDO getByPhone(String phone) {
        if (Fc.isBlank(phone)) {
            return null;
        }
        List<CallCustomerDO> list = customerDao.list(Wrappers.getQueryWrapper()
                .eq(CallCustomerDO::getPhone, phone.trim()).limit(1));
        return list.isEmpty() ? null : list.get(0);
    }

    /**
     * 按主键取档案实体（含全号）。只给服务端内部用，比如按客户档案回拨；
     * 不要把这个实体直接返回给前端。
     */
    public CallCustomerDO getById(Long id) {
        return Fc.isNull(id) ? null : customerDao.getById(id);
    }

    /**
     * 按全号取脱敏后的档案视图，弹屏直接用。
     */
    public CustomerVO viewByPhone(String phone) {
        CallCustomerDO entity = getByPhone(phone);
        return entity == null ? null : toVO(entity);
    }

    /**
     * 接通后顺手补一条占位档案（只有号码），坐席不用再切到档案页手动登记。
     * <p>已存在不重复建；并发下撞 {@code uk_itxinfei-callcenter_customer_phone} 唯一键也视为成功。
     * 未接通、内部通话、分机号等不建——那些不是客户。</p>
     *
     * @param phone 通话记录里的全号
     */
    public void autoCreateIfAbsent(String phone) {
        if (Fc.isBlank(phone)) {
            return;
        }
        String normalized = phone.trim();
        // 与手动建档同口径，顺带挡掉分机号、通道名这类短号
        if (normalized.length() < 7 || normalized.length() > 20) {
            return;
        }
        try {
            if (getByPhone(normalized) != null) {
                return;
            }
            CallCustomerDO entity = new CallCustomerDO()
                    .setPhone(normalized)
                    .setLevel(LEVEL_NORMAL)
                    .setSource(SOURCE_AUTO);
            customerDao.save(entity);
            log.info("[客户档案] 接通自动建档==>>phone={}, id={}", PhoneMasker.mask(normalized), entity.getId());
        } catch (Exception e) {
            // 唯一键冲突说明别的线程刚建好，属正常竞态，不是错误
            log.warn("[客户档案] 自动建档失败（可能已存在）==>>phone={}, error={}", PhoneMasker.mask(normalized), e.getMessage());
        }
    }

    public CustomerVO toVO(CallCustomerDO entity) {
        if (entity == null) {
            return null;
        }
        CustomerVO vo = new CustomerVO();
        vo.setId(entity.getId());
        vo.setMaskedPhone(PhoneMasker.mask(entity.getPhone()));
        vo.setName(entity.getName());
        vo.setCompany(entity.getCompany());
        vo.setTags(entity.getTags());
        vo.setLevel(entity.getLevel());
        vo.setRemark(entity.getRemark());
        vo.setUpdateTime(entity.getUpdateTime());
        vo.setSource(entity.getSource());
        return vo;
    }

    /**
     * 按本页号码批量统计通话次数：一次 {@code group by} 查完，不逐条 count。
     * <p>口径与弹屏一致——{@code call_info} 里该号码的全部记录数、有接听时间的记录数、最近一次拨打时间。
     * 统计不到就是 0 次，不影响档案列表本身返回。</p>
     */
    private void fillCallStats(List<CallCustomerDO> entities, List<CustomerVO> vos) {
        if (entities.isEmpty()) {
            return;
        }
        Set<String> phones = new LinkedHashSet<>();
        for (CallCustomerDO entity : entities) {
            if (Fc.isNotBlank(entity.getPhone())) {
                phones.add(entity.getPhone());
            }
        }
        if (phones.isEmpty()) {
            return;
        }
        QueryWrapper agg = QueryWrapper.create()
                .select("phone", "COUNT(*) AS total_calls",
                        "SUM(answer_time IS NOT NULL) AS connected_calls",
                        "MAX(call_time) AS last_call_time")
                .from(CallInfoDO.class)
                .in(CallInfoDO::getPhone, phones)
                .groupBy("phone");
        List<Row> rows = callInfoDao.getMapper().selectRowsByQuery(agg);
        Map<String, Row> byPhone = new HashMap<>();
        if (rows != null) {
            for (Row row : rows) {
                Object phone = row.get("phone");
                if (phone != null) {
                    byPhone.put(phone.toString(), row);
                }
            }
        }
        for (int i = 0; i < entities.size(); i++) {
            Row row = byPhone.get(entities.get(i).getPhone());
            if (row == null) {
                continue;
            }
            CustomerVO vo = vos.get(i);
            vo.setTotalCalls((int) longValue(row.get("total_calls")));
            vo.setConnectedCalls((int) longValue(row.get("connected_calls")));
            vo.setLastCallTime(localDateTime(row.get("last_call_time")));
        }
    }

    private long longValue(Object value) {
        return value instanceof Number ? ((Number) value).longValue() : 0L;
    }

    private LocalDateTime localDateTime(Object value) {
        if (value instanceof Date date) {
            return LocalDateTime.ofInstant(date.toInstant(), ZoneId.systemDefault());
        }
        return null;
    }

    private void validPhone(CallCustomerDO form) {
        CallcenterAssert.isTrue(form != null && Fc.isNotBlank(form.getPhone()),
                CallcenterError.Business, "客户号码不能为空");
        String phone = form.getPhone().trim();
        CallcenterAssert.isTrue(phone.length() >= 7 && phone.length() <= 20,
                CallcenterError.Business, "号码长度不对，请检查是否多点或少位");
        form.setPhone(phone);
    }

    /** 只覆盖有值的字段，留空表示"这项不改" */
    private void merge(CallCustomerDO target, CallCustomerDO form) {
        if (Fc.isNotBlank(form.getName())) {
            target.setName(form.getName());
        }
        if (Fc.isNotBlank(form.getCompany())) {
            target.setCompany(form.getCompany());
        }
        if (Fc.isNotBlank(form.getTags())) {
            target.setTags(form.getTags());
        }
        if (Fc.isNotBlank(form.getRemark())) {
            target.setRemark(form.getRemark());
        }
        if (Fc.isNotBlank(form.getPhone())) {
            target.setPhone(form.getPhone());
        }
        if (!Fc.isNull(form.getLevel())) {
            target.setLevel(form.getLevel());
        }
    }
}
