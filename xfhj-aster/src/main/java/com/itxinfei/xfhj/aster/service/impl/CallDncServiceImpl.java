package com.itxinfei.xfhj.aster.service.impl;

import com.itxinfei.xfhj.aster.constants.DncSourceEnum;
import com.itxinfei.xfhj.aster.dbs.dao.dnc.CallDncDao;
import com.itxinfei.xfhj.aster.dbs.dao.dnc.mapper.CallDncMapper;
import com.itxinfei.xfhj.aster.dbs.entity.dnc.CallDncDO;
import com.itxinfei.xfhj.aster.pojo.vo.dnc.DncQueryVO;
import com.itxinfei.xfhj.aster.service.ICallDncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.xfhj.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.xfhj.platform.dbs.support.Wrappers;
import com.itxinfei.xfhj.platform.exception.JpowerError;
import com.itxinfei.xfhj.platform.exception.JpowerAssert;
import com.itxinfei.xfhj.platform.rsp.Pg;
import com.itxinfei.xfhj.platform.util.Fc;

import java.util.regex.Pattern;

/**
 * 禁呼名单服务实现
 *
 * @author 心飞
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallDncServiceImpl extends BaseServiceImpl<CallDncMapper, CallDncDO> implements ICallDncService {

    /**
     * 号码规范化：只保留数字。外呼导入的号码可能带空格/横线/括号/+86 前缀里的分隔符，
     * 名单录入也可能手滑，不统一就会漏判。
     */
    private static final Pattern NON_DIGIT = Pattern.compile("\\D");

    private final CallDncDao callDncDao;

    @Override
    public Pg<CallDncDO> page(DncQueryVO query) {
        return callDncDao.page(query);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(CallDncDO dnc) {
        JpowerAssert.notEmpty(dnc.getPhone(), JpowerError.Business, "号码不能为空");
        String phone = normalize(dnc.getPhone());
        JpowerAssert.notTrue(callDncDao.existsPhone(phone, null), JpowerError.Business, "该号码已在禁呼名单中");
        dnc.setPhone(phone);
        if (Fc.isNull(dnc.getSource())) {
            dnc.setSource(DncSourceEnum.MANUAL);
        }
        if (Fc.isNull(dnc.getEnabled())) {
            dnc.setEnabled(Boolean.TRUE);
        }
        return save(dnc);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateDnc(CallDncDO dnc) {
        JpowerAssert.notNull(dnc.getId(), JpowerError.Business, "名单ID不能为空");
        JpowerAssert.notNull(getById(dnc.getId()), JpowerError.Business, "名单不存在");
        if (Fc.isNotBlank(dnc.getPhone())) {
            String phone = normalize(dnc.getPhone());
            JpowerAssert.notTrue(callDncDao.existsPhone(phone, dnc.getId()), JpowerError.Business, "该号码已在禁呼名单中");
            dnc.setPhone(phone);
        }
        return updateById(dnc);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        JpowerAssert.notNull(getById(id), JpowerError.Business, "名单不存在");
        return removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeEnabled(Long id, Boolean enabled) {
        JpowerAssert.notNull(enabled, JpowerError.Business, "启用状态不能为空");
        CallDncDO dnc = getById(id);
        JpowerAssert.notNull(dnc, JpowerError.Business, "名单不存在");
        dnc.setEnabled(enabled);
        return updateById(dnc);
    }

    @Override
    public boolean isBlocked(String phone) {
        if (Fc.isBlank(phone)) {
            return false;
        }
        // 只拦启用中的名单：changeEnabled 停用后，实时拦截与外呼调度都不应再命中
        String normalized = normalize(phone);
        return callDncDao.existsEnabledPhone(normalized);
    }

    private String normalize(String phone) {
        String digits = NON_DIGIT.matcher(phone.trim()).replaceAll("");
        // 国内手机号可能手工加 86 前缀，名单与外呼侧都可能出现，统一剥掉
        if (digits.length() == 13 && digits.startsWith("86")) {
            digits = digits.substring(2);
        }
        return digits;
    }
}
