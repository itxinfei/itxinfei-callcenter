package com.qidiangk.xfhj.aster.service.support;

import com.qidiangk.xfhj.aster.dbs.dao.customer.CallCustomerDao;
import com.qidiangk.xfhj.aster.dbs.entity.customer.CallCustomerDO;
import com.qidiangk.xfhj.aster.pojo.vo.customer.CustomerVO;
import com.qidiangk.xfhj.aster.utils.PhoneMasker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.qidiangk.xfhj.platform.dbs.page.PaginationContext;
import com.qidiangk.xfhj.platform.dbs.support.Wrappers;
import com.qidiangk.xfhj.platform.rsp.Pg;
import com.qidiangk.xfhj.platform.util.Fc;

import java.util.ArrayList;
import java.util.List;

/**
 * 客户档案：按号码建档、查档。
 *
 * <p>接口只出脱敏号码。全号留在库里，谁要拨号由后端自己去取，
 * 这样即便页面被人截图，也不会把客户通讯录泄出去。</p>
 *
 * @author 心飞
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallCustomerService {

    public static final int LEVEL_NORMAL = 1;
    public static final int LEVEL_IMPORTANT = 2;
    public static final int LEVEL_VIP = 3;

    private final CallCustomerDao customerDao;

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
        List<CustomerVO> list = new ArrayList<>();
        if (raw.getList() != null) {
            for (CallCustomerDO item : raw.getList()) {
                list.add(toVO(item));
            }
        }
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
        form.setSource(1);
        form.setCreateUser(operator);
        customerDao.save(form);
        return toVO(form);
    }

    /**
     * 按 ID 更新。改了号码要重新查重，不然两个客户能共用一个号。
     */
    public CustomerVO update(CallCustomerDO form, Long operator) {
        if (Fc.isNull(form) || Fc.isNull(form.getId())) {
            throw new IllegalStateException("客户ID不能为空");
        }
        CallCustomerDO entity = customerDao.getById(form.getId());
        if (entity == null) {
            throw new IllegalStateException("客户档案不存在");
        }
        if (Fc.isNotBlank(form.getPhone()) && !form.getPhone().equals(entity.getPhone())) {
            validPhone(form);
            if (getByPhone(form.getPhone()) != null) {
                throw new IllegalStateException("该号码已有档案，不能重复建档");
            }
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
        return vo;
    }

    private void validPhone(CallCustomerDO form) {
        if (form == null || Fc.isBlank(form.getPhone())) {
            throw new IllegalStateException("客户号码不能为空");
        }
        String phone = form.getPhone().trim();
        if (phone.length() < 7 || phone.length() > 20) {
            throw new IllegalStateException("号码长度不对，请检查是否多点或少位");
        }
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
