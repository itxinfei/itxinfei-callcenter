package com.itxinfei.callcenter.system.service.tenant.impl;

import cn.hutool.core.util.NumberUtil;
import com.itxinfei.callcenter.system.dbs.entity.role.CoreRoleFunction;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.common.constants.CacheNames;
import com.itxinfei.callcenter.common.enums.UserTypeEnum;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import com.itxinfei.callcenter.platform.auth.utils.ShieldUtil;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.redis.cache.CacheUtil;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.StringUtil;
import com.itxinfei.callcenter.platform.util.WebUtil;
import com.itxinfei.callcenter.system.dbs.dao.dict.CoreDictDao;
import com.itxinfei.callcenter.system.dbs.dao.org.CoreOrgDao;
import com.itxinfei.callcenter.system.dbs.dao.role.CoreFunctionDao;
import com.itxinfei.callcenter.system.dbs.dao.role.CoreRoleDao;
import com.itxinfei.callcenter.system.dbs.dao.role.CoreRoleFunctionDao;
import com.itxinfei.callcenter.system.dbs.dao.tenant.CoreTenantDao;
import com.itxinfei.callcenter.system.dbs.dao.tenant.mapper.CoreTenantMapper;
import com.itxinfei.callcenter.system.dbs.entity.dict.CoreDict;
import com.itxinfei.callcenter.system.dbs.entity.org.CoreOrg;
import com.itxinfei.callcenter.system.dbs.entity.role.CoreRole;
import com.itxinfei.callcenter.system.dbs.entity.tenant.CoreTenant;
import com.itxinfei.callcenter.system.service.tenant.TenantService;
import com.itxinfei.callcenter.system.vo.CoreTenantVO;
import com.itxinfei.callcenter.system.vo.SelectVO;
import com.itxinfei.callcenter.system.vo.TenantCreateVO;
import com.itxinfei.callcenter.system.vo.TenantInfoVO;
import com.itxinfei.callcenter.system.api.tenant.TenantDeleteGuard;
import com.itxinfei.callcenter.user.api.dto.CoreUserDTO;
import com.itxinfei.callcenter.user.api.feign.UserClient;
import org.springframework.beans.factory.ObjectProvider;

import java.util.*;
import java.util.stream.Collectors;

import static com.itxinfei.callcenter.common.constants.ServiceCodeConstants.CODE_EXIST;
import static com.itxinfei.callcenter.common.constants.ServiceCodeConstants.DOMAIN_EXIST;
import static com.itxinfei.callcenter.platform.dbs.tenant.TenantConstant.DEFAULT_TENANT_CODE;
import static com.itxinfei.callcenter.platform.dbs.tenant.TenantConstant.TENANT_ACCOUNT_NUMBER;
import static com.itxinfei.callcenter.platform.dbs.tenant.TenantConstant.getLicenseKey;
import static com.itxinfei.callcenter.platform.dbs.tenant.TenantConstant.tenantCode;
import static com.itxinfei.callcenter.platform.constants.CallcenterConstants.TOP_CODE;

/**
 * 租户业务实现
 * 
 * @author itxinfei（心飞为你飞）
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class TenantServiceImpl extends BaseServiceImpl<CoreTenantMapper, CoreTenant> implements TenantService {

    private final CoreTenantDao tenantDao;
    private final CoreOrgDao orgDao;
    private final CoreRoleDao roleDao;
    private final CoreFunctionDao functionDao;
    private final CoreRoleFunctionDao roleFunctionDao;
    private final CoreDictDao dictDao;
    private final UserClient userClient;
    private final TenantLocalDataRemover localDataRemover;
    private final ObjectProvider<TenantDeleteGuard> tenantDeleteGuard;

    @Override
    public boolean updateById(CoreTenant tenant){
		if (Fc.isNotBlank(tenant.getDomain())) {
			CoreTenant coreTenant = tenantDao.getOneByField(CoreTenant::getDomain,tenant.getDomain());
			CallcenterAssert.notTrue(Fc.notNull(coreTenant) && !NumberUtil.equals(coreTenant.getId(),tenant.getId()), CallcenterError.Business, DOMAIN_EXIST);
		}

        tenant.setTenantCode(null);
        if (Fc.notNull(tenant.getExpireTime()) || Fc.notNull(tenant.getAccountNumber())){
            CoreTenant coreTenant = tenantDao.getById(tenant.getId());
            Date expireTime = Fc.isNull(tenant.getExpireTime()) ? coreTenant.getExpireTime() : tenant.getExpireTime();
            Integer accountNumber = Fc.isNull(tenant.getAccountNumber()) ? coreTenant.getAccountNumber() : tenant.getAccountNumber();
            tenant.setLicenseKey(getLicenseKey(accountNumber,expireTime));
        }

		CacheUtil.clear(CacheNames.TENANT_KEY);
        return tenantDao.updateById(tenant);
    }

	@Override
	public boolean removeByIds(List<Long> ids) {
		List<CoreTenant> tenants = ids.stream()
				.map(tenantDao::getById)
				.filter(Objects::nonNull)
				.toList();
        CallcenterAssert.isTrue(tenants.stream().noneMatch(tenant ->
                        Fc.equalsValue(DEFAULT_TENANT_CODE, tenant.getTenantCode())),
                CallcenterError.Business, "平台默认租户不能删除");
        tenants.forEach(tenant -> CallcenterAssert.isTrue(Fc.equalsValue(0, tenant.getEnabled()),
                CallcenterError.Business, "租户 " + tenant.getTenantCode() + " 未停用，请先停用再删除"));

		List<String> tenantCodes = tenants.stream()
				.map(CoreTenant::getTenantCode)
				.filter(Fc::isNotBlank)
				.distinct()
				.toList();
		TenantDeleteGuard guard = tenantDeleteGuard.getIfAvailable();
		if (guard != null) {
			guard.assertDeletable(tenantCodes);
		}

		CacheUtil.clear(CacheNames.TENANT_KEY);

        if (Fc.isNotEmpty(tenantCodes)) {
            // 先删远端不可回滚的用户/岗位数据：失败则本地保持原样可安全重试；成功后再删本地，本地失败残留可由重试收敛
            R<Boolean> removedUsers = userClient.removeTenantAll(tenantCodes);
            // Rpc 错误模板为「rpc异常[retcode:%s,retmsg:%s]」，须传 code、message 两个参数。
            // 成功语义只看 status/code：removeTenantAll 远端返回 R.status(boolean)，data 恒为 null，不能拿 data 判成功（D-T9-06）
            CallcenterAssert.isTrue(!Fc.isNull(removedUsers)
                            && removedUsers.isStatus(),
                    CallcenterError.Rpc, Fc.isNull(removedUsers) ? null : removedUsers.getCode(),
                    Fc.isNull(removedUsers) ? null : removedUsers.getMessage());
        }
		// 本地多表删除在同一事务内完成，任一步失败整体回滚，避免孤儿数据
		// 幂等：本次 id 全部已不存在（重复删除 / 已逻辑删）视为成功，不再抛 505（D-T9-07）
		return localDataRemover.remove(ids, tenantCodes) || tenants.isEmpty();
	}

    @Override
    @Transactional
    public Long save(TenantCreateVO tenant) {
		if (Fc.isNotBlank(tenant.getTenantCode())) {
			CallcenterAssert.notTrue(tenantDao.existsByField(CoreTenant::getTenantCode,tenant.getTenantCode()), CallcenterError.Business,CODE_EXIST);
		}
		if (Fc.isNotBlank(tenant.getDomain())){
			CallcenterAssert.notTrue(tenantDao.existsByField(CoreTenant::getDomain,tenant.getDomain()), CallcenterError.Business,DOMAIN_EXIST);
		}

        if (Fc.isBlank(tenant.getTenantCode())){
			List<String> tenantCodeList = tenantDao.listTenantCode();
            tenant.setTenantCode(tenantCode(tenantCodeList));
        }
        if (Fc.isNull(tenant.getAccountNumber())){
            tenant.setAccountNumber(TENANT_ACCOUNT_NUMBER);
        }
        tenant.setLicenseKey(getLicenseKey(tenant.getAccountNumber(),tenant.getExpireTime()));
        if (tenantDao.save(tenant)){
            //创建租户默认部门
            CoreOrg org = new CoreOrg();
            org.setParentId(Fc.toLong(TOP_CODE));
            org.setName(tenant.getTenantName());
            org.setCode(tenant.getTenantCode());
            if (ShieldUtil.isRoot()){
                org.setTenantCode(tenant.getTenantCode());
            }
            org.setAncestorId(TOP_CODE);
            org.setSort(1);
            org.setContactName(tenant.getContactName());
            org.setContactPhone(tenant.getContactPhone());
            org.setAddress(tenant.getAddress());
            orgDao.save(org);
            //创建租户默认角色
            CoreRole role = new CoreRole();
            role.setIsSysRole(Boolean.TRUE);
            role.setName(tenant.getTenantName()+"-管理员");
            role.setParentId(Fc.toLong(TOP_CODE));
            role.setRemark("这是系统内置角色，不要删除，会影响功能");
            if (ShieldUtil.isRoot()){
                role.setTenantCode(tenant.getTenantCode());
            }
            roleDao.save(role);
            //创建租户初始权限

            List<Long> functionIds = functionDao.queryNoMenuIdByTop();

            if (Fc.isNotEmpty(tenant.getFunctionCode())){
                functionIds.addAll(functionDao.getAllIdByCode(tenant.getFunctionCode()));
            }
            roleFunctionDao.saveFunctions(functionIds, role.getId());

            //创建租户默认字典
			List<CoreDict> dictList = dictDao.listByField(CoreDict::getTenantCode, DEFAULT_TENANT_CODE);
			Map<Long,Long> map = new HashMap<>(dictList.size());
			dictList = dictList.stream().peek(dict->{
				dict.setTenantCode(tenant.getTenantCode());
				Long id = Fc.randomSnowFlakeId();
				//把旧ID和新ID的对应关系存储起来
				map.put(dict.getId(),id);
				dict.setId(id);
			}).collect(Collectors.toList());
			dictList = dictList.stream().peek(dict -> {
				if (!Fc.equalsValue(dict.getParentId(),TOP_CODE)){
					dict.setParentId(map.get(dict.getParentId()));
				}
			}).collect(Collectors.toList());
			dictDao.saveBatch(dictList);

            //创建租户默认用户：放在本地事务提交之后执行，远程调用不参与本地事务，避免长事务占用数据库连接。
            //提交后失败无法回滚已建租户，仅记录 error 告警，由管理员在用户管理手动补建后重试删除/重建
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        createDefaultAdmin(tenant.getTenantName(), tenant.getTenantCode(), org.getId(), role.getId());
                    }
                });
            } else {
                // 无事务上下文（理论上仅可能来自内部直调）：直接建号，保持既有行为
                createDefaultAdmin(tenant.getTenantName(), tenant.getTenantCode(), org.getId(), role.getId());
            }

			CacheUtil.clear(CacheNames.TENANT_KEY);
            return tenant.getId();
        }
        return null;
    }

    /**
     * 创建租户默认管理员。由本地事务提交后的回调触发：远程调用失败不回滚已建租户，仅记录告警，需人工补建。
     */
    private void createDefaultAdmin(String tenantName, String tenantCode, Long orgId, Long roleId) {
        CoreUserDTO user = new CoreUserDTO();
        user.setLoginId("admin");
        user.setNickName(tenantName + "-管理员");
        user.setUserName(tenantName + "-管理员");
        user.setUserType(UserTypeEnum.USER_TYPE_SYSTEM.getValue());
        user.setBirthday(new Date());
        user.setActivationStatus(Boolean.TRUE);
        user.setOrgId(orgId);
        user.setTenantCode(tenantCode);
        user.setRoleIds(Collections.singletonList(roleId));
        try {
            R<Long> r = userClient.saveUser(user);
            if (Fc.isNull(r) || !r.isStatus() || Fc.isNull(r.getData())) {
                log.error("租户 {} 默认管理员创建失败: code={}, message={}", tenantCode,
                        Fc.isNull(r) ? null : r.getCode(), Fc.isNull(r) ? null : r.getMessage());
                return;
            }
            log.info("租户 {} 默认管理员创建成功, userId={}", tenantCode, r.getData());
        } catch (Exception e) {
            log.error("租户 {} 默认管理员创建异常", tenantCode, e);
        }
    }

    @Override
    public boolean setting(List<Long> ids, Integer accountNumber, Date expireTime) {
        String licenseKey = getLicenseKey(accountNumber,expireTime);
        List<CoreTenant> tenantList = new ArrayList<>();
        ids.forEach(id -> {
			CoreTenant tenant = new CoreTenant();
            tenant.setAccountNumber(accountNumber);
            tenant.setExpireTime(expireTime);
            tenant.setId(id);
            tenant.setLicenseKey(licenseKey);
            tenantList.add(tenant);
        });
		CacheUtil.clear(CacheNames.TENANT_KEY);
        return tenantDao.updateBatch(tenantList);
    }

    @Override
    public Map<String, String> config(Long id) {
        return tenantDao.config(id);
    }

    @Override
    public Map<String, String> configByCode(String tenantCode) {
        if (Fc.isBlank(tenantCode)) {
            return java.util.Map.of();
        }
        CoreTenant tenant = tenantDao.getOneByField(CoreTenant::getTenantCode, tenantCode);
        return tenant == null ? java.util.Map.of() : tenantDao.config(tenant.getId());
    }

    @Override
    public boolean updateConfig(Long id, Map<String, String> config) {
        return tenantDao.updateConfig(id, config);
    }

	@Override
	public Pg<CoreTenant> pageByMap(Map<String, Object> map) {
		return tenantDao.pg(Wrappers.getQueryWrapper(map));
	}

	@Override
	public Pg<CoreTenantVO> pageByMapVO(Map<String, Object> map) {
		Pg<CoreTenant> pg = pageByMap(map);
		return Pg.of(pg.getTotal(), pg.getList().stream().map(this::toVO).toList());
	}

	private CoreTenantVO toVO(CoreTenant row) {
		CoreTenantVO vo = new CoreTenantVO();
		BeanUtils.copyProperties(row, vo);
		return vo;
	}

	@Override
	public List<SelectVO> select(String tenantName) {
		return tenantDao.select(tenantName);
	}

	@Override
	public TenantInfoVO queryByDomain(String domain) {
		if (Fc.isBlank(domain) && WebUtil.getRequest() != null){
			domain = WebUtil.getRequest().getServerName();
		}
		domain = StringUtil.removeAllSuffix(domain, "/");
		Optional<CoreTenant> tenantOptional = tenantDao.getByDomain(domain);

		if (tenantOptional.isPresent()){
			CoreTenant tenant = tenantOptional.get();
			// 本接口在匿名白名单内（按域名识别租户），只暴露登录页需要的 title/domain/tenantCode；
			// config 由 root 可写，不匿名下发，避免配置项经匿名接口外泄
			return new TenantInfoVO()
					.setTitle(tenant.getTenantName())
					.setDomain(tenant.getDomain())
					.setTenantCode(tenant.getTenantCode());
		}
		return null;
	}

}
