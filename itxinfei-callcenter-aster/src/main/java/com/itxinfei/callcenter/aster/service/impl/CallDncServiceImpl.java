package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.constants.DncScopeEnum;
import com.itxinfei.callcenter.aster.constants.DncSourceEnum;
import com.itxinfei.callcenter.aster.dbs.dao.dnc.CallDncDao;
import com.itxinfei.callcenter.aster.dbs.dao.dnc.CallDncOverrideDao;
import com.itxinfei.callcenter.aster.dbs.dao.dnc.mapper.CallDncMapper;
import com.itxinfei.callcenter.aster.dbs.entity.dnc.CallDncDO;
import com.itxinfei.callcenter.aster.dbs.entity.dnc.CallDncOverrideDO;
import com.itxinfei.callcenter.aster.pojo.dto.DncCheckResult;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncImportResultVO;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncImportVO;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.dnc.DncVO;
import com.itxinfei.callcenter.aster.service.ICallDncService;
import com.itxinfei.callcenter.aster.utils.PhoneUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.dbs.tenant.TenantBroker;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 禁呼名单服务实现
 *
 * @author itxinfei
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallDncServiceImpl extends BaseServiceImpl<CallDncMapper, CallDncDO> implements ICallDncService {

    /** 单次导入上限，与外呼号码池保持一致，避免一次贴入几十万行 */
    private static final int MAX_IMPORT_PHONES = 5000;

    private final CallDncDao callDncDao;

    private final CallDncOverrideDao callDncOverrideDao;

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
        // 层级默认「租户」：管理端录入的名单只对本租户生效，全局名单由平台侧单独维护（C2）
        if (Fc.isNull(dnc.getScope())) {
            dnc.setScope(DncScopeEnum.TENANT);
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

    /**
     * 三层判定实现：覆盖优先于名单；全局行 tenant_code=GLOBAL。
     * <p>整段跑在 {@link TenantBroker#noneAs} 里——自动租户过滤是等值条件，会把 GLOBAL 行挡掉（见 docs/74 §〇）。</p>
     */
    @Override
    public DncCheckResult check(String phone, String tenantCode) {
        String normalized = normalize(phone);
        if (Fc.isBlank(normalized)) {
            return DncCheckResult.allow();
        }
        return TenantBroker.noneAs(() -> {
            // 1) 人工覆盖：单条即裁决，不再往下看名单
            for (CallDncOverrideDO override : callDncOverrideDao.listActive(tenantCode, normalized)) {
                consumeIfSingle(override);
                if (CallDncOverrideDO.MODE_ALLOW.equals(override.getMode())) {
                    return DncCheckResult.allow();
                }
                return DncCheckResult.block("OVERRIDE", "命中人工拉黑");
            }

            // 2) 名单：全局行优先于租户行（租户想放行走「覆盖」）
            List<CallDncDO> hits = callDncDao.listEnabledForTenant(tenantCode, normalized);
            for (CallDncDO hit : hits) {
                if (DncScopeEnum.GLOBAL == hit.getScope()
                        || DncScopeEnum.GLOBAL_TENANT_CODE.equals(hit.getTenantCode())) {
                    return DncCheckResult.block("GLOBAL", "命中全局禁呼名单");
                }
            }
            if (!hits.isEmpty()) {
                CallDncDO hit = hits.get(0);
                return DncCheckResult.block("TENANT", "命中租户禁呼名单");
            }
            return DncCheckResult.allow();
        });
    }

    /** 单次例外命中即消费；日清/永久不动。消费失败不阻塞判定，最坏结果是下一通再放一次。 */
    private void consumeIfSingle(CallDncOverrideDO override) {
        if (!CallDncOverrideDO.EFFECT_SINGLE.equals(override.getEffect())) {
            return;
        }
        try {
            callDncOverrideDao.consume(override.getId());
        } catch (Exception e) {
            log.warn("[禁呼名单] 单次例外消费失败 id={}", override.getId(), e);
        }
    }

    /**
     * 号码规范化统一走 {@link PhoneUtils#normalize}，拦截守卫（CallDncServiceImpl 之外的调用方）不再各写一份。
     */
    private String normalize(String phone) {
        return PhoneUtils.normalize(phone);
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
