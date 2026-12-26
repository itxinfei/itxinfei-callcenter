package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.constants.DncSourceEnum;
import com.itxinfei.callcenter.aster.dbs.dao.dnc.CallDncDao;
import com.itxinfei.callcenter.aster.dbs.dao.dnc.mapper.CallDncMapper;
import com.itxinfei.callcenter.aster.dbs.entity.dnc.CallDncDO;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncImportResultVO;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncImportVO;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncVO;
import com.itxinfei.callcenter.aster.service.ICallDncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 禁呼名单服务实现
 *
 * @author itxinfei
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

    /** 单次导入上限，与外呼号码池保持一致，避免一次贴入几十万行 */
    private static final int MAX_IMPORT_PHONES = 5000;

    private final CallDncDao callDncDao;

    @Override
    public Pg<DncVO> page(DncQueryVO query) {
        Pg<CallDncDO> source = callDncDao.page(query);
        return Pg.of(source.getTotal(), source.getList().stream().map(this::toVO).toList());
    }

    @Override
    public DncVO detail(Long id) {
        return toVO(loadById(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(CallDncDO dnc) {
        CallcenterAssert.notEmpty(dnc.getPhone(), CallcenterError.Business, "号码不能为空");
        String phone = normalize(dnc.getPhone());
        CallcenterAssert.notTrue(callDncDao.existsPhone(phone, null), CallcenterError.Business, "该号码已在禁呼名单中");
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
        CallcenterAssert.notNull(dnc.getId(), CallcenterError.Business, "名单ID不能为空");
        CallcenterAssert.notNull(getById(dnc.getId()), CallcenterError.Business, "名单不存在");
        if (Fc.isNotBlank(dnc.getPhone())) {
            String phone = normalize(dnc.getPhone());
            CallcenterAssert.notTrue(callDncDao.existsPhone(phone, dnc.getId()), CallcenterError.Business, "该号码已在禁呼名单中");
            dnc.setPhone(phone);
        }
        return updateById(dnc);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        CallcenterAssert.notNull(getById(id), CallcenterError.Business, "名单不存在");
        return removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeEnabled(Long id, Boolean enabled) {
        CallcenterAssert.notNull(enabled, CallcenterError.Business, "启用状态不能为空");
        CallDncDO dnc = getById(id);
        CallcenterAssert.notNull(dnc, CallcenterError.Business, "名单不存在");
        dnc.setEnabled(enabled);
        return updateById(dnc);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DncImportResultVO importPhones(DncImportVO request) {
        CallcenterAssert.notNull(request, CallcenterError.Business, "导入参数不能为空");
        List<String> parsed = parseImportPhones(request.getPhones());
        CallcenterAssert.isTrue(!parsed.isEmpty(), CallcenterError.Business, "没有解析到有效号码");
        CallcenterAssert.isTrue(parsed.size() <= MAX_IMPORT_PHONES, CallcenterError.Business,
                "单次最多导入 " + MAX_IMPORT_PHONES + " 个号码");

        // 先批内去重再查库：同批重复不重复占 in 查询，也不影响跳过计数口径
        List<String> distinct = new ArrayList<>(new LinkedHashSet<>(parsed));
        Set<String> exists = callDncDao.listExistingPhones(distinct);
        List<String> fresh = distinct.stream().filter(phone -> !exists.contains(phone)).toList();
        int duplicateSkipped = parsed.size() - fresh.size();

        int imported = 0;
        if (!fresh.isEmpty()) {
            String remark = Fc.isBlank(request.getRemark()) ? null : request.getRemark().trim();
            List<CallDncDO> rows = fresh.stream()
                    .map(phone -> new CallDncDO().setPhone(phone)
                            .setSource(DncSourceEnum.IMPORT)
                            .setEnabled(Boolean.TRUE)
                            .setRemark(remark))
                    .toList();
            CallcenterAssert.isTrue(callDncDao.saveBatch(rows), CallcenterError.Business,
                    "禁呼名单写入失败，请稍后重试");
            imported = rows.size();
        }
        log.info("[禁呼名单] 批量导入完成：解析 {}，新增 {}，跳过 {}",
                parsed.size(), imported, duplicateSkipped);
        return new DncImportResultVO(imported, duplicateSkipped);
    }

    /**
     * 解析并规范化导入文本：按换行/逗号/分号分记录（一行一个或逗号分隔），
     * 记录内部的空格、横线、括号、+86 前缀都允许——例如 "+86 138-0000-1234" 必须作为一个整体，
     * 若按空白切分会把 "+86" 单独切成非法号码。统一 normalize 后再校验 5-11 位。
     */
    private List<String> parseImportPhones(String text) {
        CallcenterAssert.notNull(text, CallcenterError.Business, "号码不能为空");
        List<String> invalid = new ArrayList<>();
        List<String> phones = new ArrayList<>();
        for (String record : text.split("[\n,，;；]+")) {
            if (Fc.isBlank(record)) {
                continue;
            }
            String phone = normalize(record);
            if (!phone.matches("^\\d{5,11}$")) {
                invalid.add(record.trim());
                continue;
            }
            phones.add(phone);
        }
        CallcenterAssert.isTrue(invalid.isEmpty(), CallcenterError.Business,
                "有 " + invalid.size() + " 个号码格式不正确（支持 5-11 位数字，可带 +86）："
                        + String.join("、", invalid.stream().limit(5).toList()));
        return phones;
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

    private CallDncDO loadById(Long id) {
        CallDncDO dnc = getById(id);
        CallcenterAssert.notNull(dnc, CallcenterError.Business, "名单不存在");
        return dnc;
    }

    private DncVO toVO(CallDncDO dnc) {
        DncVO vo = new DncVO();
        BeanUtils.copyProperties(dnc, vo);
        return vo;
    }
}
