package com.itxinfei.callcenter.user.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.collection.ListUtil;
import cn.hutool.core.lang.Validator;
import cn.hutool.core.util.NumberUtil;
import com.mybatisflex.core.util.UpdateEntity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;
import com.itxinfei.callcenter.common.constants.CacheNames;
import com.itxinfei.callcenter.common.constants.DefaultValConstants;
import com.itxinfei.callcenter.common.constants.ParamsConstants;
import com.itxinfei.callcenter.common.enums.IdTypeEnum;
import com.itxinfei.callcenter.common.enums.UserTypeEnum;
import com.itxinfei.callcenter.common.validated.group.Validation;
import com.itxinfei.callcenter.platform.auth.utils.ShieldUtil;
import com.itxinfei.callcenter.platform.auth.utils.constant.RoleConstant;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.dbs.tenant.CallcenterTenantProperties;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.throwable.BusinessException;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.redis.cache.CacheUtil;
import com.itxinfei.callcenter.platform.redis.cache.RedisService;
import com.itxinfei.callcenter.platform.constants.StringPool;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.DigestUtil;
import com.itxinfei.callcenter.platform.util.Fc;
import com.itxinfei.callcenter.platform.util.UuidUtil;
import com.itxinfei.callcenter.system.api.cache.SystemCache;
import com.itxinfei.callcenter.system.api.cache.param.ParamCache;
import com.itxinfei.callcenter.system.api.dto.TenantDTO;
import com.itxinfei.callcenter.user.dbs.dao.CorePostDao;
import com.itxinfei.callcenter.user.dbs.dao.CoreUserDao;
import com.itxinfei.callcenter.user.dbs.dao.CoreUserRoleDao;
import com.itxinfei.callcenter.user.dbs.dao.mapper.CoreUserMapper;
import com.itxinfei.callcenter.user.dbs.entity.CorePost;
import com.itxinfei.callcenter.user.dbs.entity.CoreUser;
import com.itxinfei.callcenter.user.dbs.entity.CoreUserRole;
import com.itxinfei.callcenter.user.pojo.UserByRoleBO;
import com.itxinfei.callcenter.user.service.CoreUserService;
import com.itxinfei.callcenter.user.pojo.LoginUserVO;
import com.itxinfei.callcenter.user.pojo.UserVO;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static com.itxinfei.callcenter.common.constants.CacheNames.TOKEN_REFRESH_KEY;
import static com.itxinfei.callcenter.common.constants.CacheNames.TOKEN_USER_KEY;
import static com.itxinfei.callcenter.common.constants.ServiceCodeConstants.*;
import static com.itxinfei.callcenter.platform.dbs.tenant.TenantConstant.DEFAULT_TENANT_CODE;
import static com.itxinfei.callcenter.platform.dbs.tenant.TenantConstant.TENANT_ACCOUNT_NUMBER;
import static com.itxinfei.callcenter.platform.dbs.tenant.TenantConstant.getAccountNumber;

/**
 * 用户服务
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CoreUserServiceImpl extends BaseServiceImpl<CoreUserMapper, CoreUser> implements CoreUserService {

    private final CoreUserDao coreUserDao;
	private final CorePostDao corePostDao;
    private final CoreUserRoleDao coreUserRoleDao;
    private final RedisService redisService;
    private final CallcenterTenantProperties tenantProperties;

    @Override
    public Pg<UserVO> listPage(Map<String, Object> map) {
        Pg<UserVO> userVo = coreUserDao.pageVO(map);
        // 查询用户在线信息：一次 SCAN 取回全部 user token 并按 userId 分组计数，替代逐用户 KEYS 的 N+1 全库扫描
        Map<Long, Integer> onlineCounts = new HashMap<>();
        try (Cursor<String> cursor = redisService.scan(ScanOptions.scanOptions()
                .match(TOKEN_USER_KEY + "*").count(1000).build())) {
            while (cursor.hasNext()) {
                String key = cursor.next();
                if (!key.startsWith(TOKEN_USER_KEY)) continue;
                String rest = key.substring(TOKEN_USER_KEY.length());
                int idx = rest.indexOf(StringPool.COLON);
                if (idx <= 0) continue;
                try {
                    Long uid = Long.valueOf(rest.substring(0, idx));
                    onlineCounts.merge(uid, 1, Integer::sum);
                } catch (NumberFormatException e) {
                    log.warn("[用户列表] 忽略无法解析的 token key: {}", key);
                }
            }
        }
        userVo.getList().forEach(user -> user.setOnLine(onlineCounts.getOrDefault(user.getId(), 0)));
        return userVo;
    }

    @Override
    public List<UserVO> list(Map<String, Object> map) {
        return coreUserDao.listVO(map);
    }

    @Override
    public List<UserVO> list(Map<String, Object> map, int limit) {
        return coreUserDao.listVO(map, limit);
    }

    @Override
    public boolean save(CoreUser coreUser) {
        setActivationStatus(coreUser);
		if (Fc.isBlank(coreUser.getPassword())) {
			coreUser.setPassword(DigestUtil.pwdEncrypt(ParamCache.getString(ParamsConstants.USER_DEFAULT_PASSWORD, DefaultValConstants.DEFAULT_USER_PASSWORD)));
		}
        return coreUserDao.save(coreUser);
    }

    private void setActivationStatus(CoreUser coreUser) {
        if (Fc.isNull(coreUser.getActivationStatus())){
            Integer isActivation = ParamCache.getInt(ParamsConstants.IS_ACTIVATION, DefaultValConstants.DEFAULT_USER_ACTIVATION);
            coreUser.setActivationStatus(Fc.toBool(isActivation));
        }

        if (!coreUser.getActivationStatus()){
            coreUser.setActivationCode(UuidUtil.create10UUidNum());
            coreUser.setActivationStatus(Boolean.FALSE);
        }
    }


    @Override
    public Boolean deleteByIds(List<Long> ids) {
        ids = new ArrayList<>(ids);

        if(CollUtil.containsAny(ids, ListUtil.of(RoleConstant.ROOT_ID, RoleConstant.ANONYMOUS_ID))){
            ids.removeIf(obj -> NumberUtil.equals(obj,RoleConstant.ROOT_ID) || NumberUtil.equals(obj,RoleConstant.ANONYMOUS_ID));
            CallcenterAssert.notGeZero(ids.size(), CallcenterError.Business, USER_NOT_DELETE);
        }

        boolean is = coreUserDao.removeByIds(ids);
        if (is){
            coreUserRoleDao.deleteByUserIds(ids);
        }
        return is;
    }

    @Override
    public Boolean updateUser(@Validated(Validation.Update.class) CoreUser coreUser) {
        if (Fc.notNull(coreUser.getIdType()) && IdTypeEnum.ID_CARD.getValue().equals(coreUser.getIdType())) {
            if (Fc.isNotBlank(coreUser.getIdNo()) && !Validator.isCitizenId(coreUser.getIdNo())) {
                CallcenterAssert.createException(CallcenterError.Business, IDCARD_NOT_LEGAL);
            }
        }

        if (StringUtils.isNotBlank(coreUser.getLoginId())) {
            CoreUser user = this.selectUserLoginId(coreUser.getLoginId(), coreUser.getTenantCode());
            if (user != null && !NumberUtil.equals(user.getId(), coreUser.getId())) {
                CallcenterAssert.createException(CallcenterError.Business, LOGIN_ID_EXISTS);
            }
        }

        if (StringUtils.isNotBlank(coreUser.getTelephone())) {
            CoreUser user = this.selectByPhone(coreUser.getTelephone(), coreUser.getTenantCode());
            if (user != null && !NumberUtil.equals(user.getId(), coreUser.getId())) {
                CallcenterAssert.createException(CallcenterError.Business, MOBILE_EXISTS);
            }
        }

        CoreUser user = coreUserDao.getById(coreUser.getId());
        CallcenterAssert.notNull(user, CallcenterError.NotFind,NOT_FOUND_USER);

        // 不能修改密码和租户
        coreUser.setPassword(null);
        coreUser.setTenantCode(null);

        CacheUtil.clear(CacheNames.USER_KEY);
        return coreUserDao.updateById(coreUser);
    }

    @Override
    public CoreUser selectUserLoginId(String loginId,String tenantCode) {
        return coreUserDao.getByField(loginId, tenantCode);
    }

    @Override
    public boolean validatePassword(String account, String password, String tenantCode) {
        String userPassword = coreUserDao.getPassword(account, tenantCode);
        return DigestUtil.checkPwd(password, userPassword);
    }

    @Override
    public UserVO selectUserById(Long id) {
        return coreUserDao.selectAllById(id);
    }

    @Override
    public CoreUser selectUserByOtherCode(String otherCode, String tenantCode) {
        return coreUserDao.getOneByField(CoreUser::getOtherCode, otherCode);
    }

    @Override
    public Long saveUser(CoreUser user, List<Long> roleIds) {
		user.setPassword(DigestUtil.pwdEncrypt(Fc.toStr(user.getPassword(), ParamCache.getString(ParamsConstants.USER_DEFAULT_PASSWORD, DefaultValConstants.DEFAULT_USER_PASSWORD))));
        if (coreUserDao.save(user)){
            if (Fc.isNotEmpty(roleIds)) {
                List<CoreUserRole> userRoleList = new ArrayList<>();
                roleIds.forEach(roleId->{
                    CoreUserRole userRole = new CoreUserRole();
                    userRole.setUserId(user.getId());
                    userRole.setRoleId(roleId);
                    userRoleList.add(userRole);
                });
                if (Fc.isNotEmpty(userRoleList)){
                    coreUserRoleDao.saveBatch(userRoleList);
                }
            }
            return user.getId();
        }
        return null;
    }

    @Override
    public boolean resetPassword(List<Long> ids) {
        String pass = DigestUtil.pwdEncrypt(ParamCache.getString(ParamsConstants.USER_DEFAULT_PASSWORD, DefaultValConstants.DEFAULT_USER_PASSWORD));
        // 批量重置密码后，这些用户的旧 refresh 登记一并失效
        ids.forEach(id -> redisService.delete(TOKEN_REFRESH_KEY + id));
        return coreUserDao.updatePassword(pass, ids);
    }

    /**
     * 构造去重断言：按 keyExtractor 取出的键判断重复。
     * <p>原实现用 ConcurrentHashMap 做局部去重属误用，且三元表达式优先级导致
     * “loginId 重复但手机为空”时会被当成不重复保留下来；改为普通 HashSet + 显式谓词。</p>
     */
    private <T> Predicate<T> filterUser(Function<? super T, CoreUser> keyExtractor) {
        Set<Object> loginIds = new HashSet<>();
        Set<Object> phones = new HashSet<>();

        return object -> {
            CoreUser user = keyExtractor.apply(object);
            if (!loginIds.add(user.getLoginId())) {
                return false;
            }
            String telephone = user.getTelephone();
            return Fc.isBlank(telephone) || phones.add(telephone);
        };
    }

    @Override
    public boolean insertBatch(List<CoreUser> list,boolean isCover) {

        String password = DigestUtil.pwdEncrypt(ParamCache.getString(ParamsConstants.USER_DEFAULT_PASSWORD, DefaultValConstants.DEFAULT_USER_PASSWORD));
        String currentTenant = Fc.toStr(ShieldUtil.getTenantCode(), DEFAULT_TENANT_CODE);
        boolean root = ShieldUtil.isRoot();

        // 第一遍：行级校验 + 归属租户 + 收集待比对键，不再逐行查库
        List<CoreUser> candidates = new ArrayList<>();
        Map<String, Set<String>> loginIdsByTenant = new HashMap<>();
        Map<String, Set<String>> phonesByTenant = new HashMap<>();
        for (CoreUser coreUser : list) {
            if (Fc.isBlank(coreUser.getLoginId())){
                continue;
            }
            if (Fc.isNotBlank(coreUser.getTelephone()) && !Validator.isMobile(coreUser.getTelephone())){
                continue;
            }
            if (Fc.isNotBlank(coreUser.getEmail()) && !Validator.isEmail(coreUser.getEmail())){
                continue;
            }
            if (Fc.isNotBlank(coreUser.getIdNo()) && IdTypeEnum.ID_CARD.getValue().equals(coreUser.getIdType()) && !Validator.isCitizenId(coreUser.getIdNo())){
                continue;
            }

            coreUser.setPassword(password);
            coreUser.setUserType(UserTypeEnum.USER_TYPE_SYSTEM.getValue());

            if (root){
                coreUser.setTenantCode(Fc.isBlank(coreUser.getTenantCode())? currentTenant:coreUser.getTenantCode());
            }else {
                coreUser.setTenantCode(currentTenant);
            }

            setActivationStatus(coreUser);
            candidates.add(coreUser);

            String tenantCode = coreUser.getTenantCode();
            loginIdsByTenant.computeIfAbsent(tenantCode, key -> new HashSet<>()).add(coreUser.getLoginId());
            if (Fc.isNotBlank(coreUser.getTelephone())){
                phonesByTenant.computeIfAbsent(tenantCode, key -> new HashSet<>()).add(coreUser.getTelephone());
            }
        }

        // 每个租户只查两次库：既有 loginId / phone -> 用户ID
        Map<String, Map<String, Long>> loginIdOwner = new HashMap<>();
        for (Map.Entry<String, Set<String>> entry : loginIdsByTenant.entrySet()) {
            Map<String, Long> owners = coreUserDao.listByLoginIds(entry.getKey(), entry.getValue()).stream()
                    .collect(Collectors.toMap(CoreUser::getLoginId, CoreUser::getId, (a, b) -> a));
            loginIdOwner.put(entry.getKey(), owners);
        }
        Map<String, Map<String, Long>> phoneOwner = new HashMap<>();
        for (Map.Entry<String, Set<String>> entry : phonesByTenant.entrySet()) {
            Map<String, Long> owners = coreUserDao.listByPhones(entry.getKey(), entry.getValue()).stream()
                    .collect(Collectors.toMap(CoreUser::getTelephone, CoreUser::getId, (a, b) -> a));
            phoneOwner.put(entry.getKey(), owners);
        }

        // 第二遍：套用覆盖规则
        List<CoreUser> userList = new ArrayList<>(candidates.size());
        for (CoreUser coreUser : candidates) {
            String tenantCode = coreUser.getTenantCode();
            Map<String, Long> loginOwners = loginIdOwner.getOrDefault(tenantCode, Collections.emptyMap());
            Map<String, Long> phoneOwners = phoneOwner.getOrDefault(tenantCode, Collections.emptyMap());

            Long loginOwnedId = loginOwners.get(coreUser.getLoginId());
            if (Fc.notNull(loginOwnedId)){
                if (isCover){
                    coreUser.setId(loginOwnedId);
                }else {
                    //如果loginID重复但是不进行覆盖则去除
                    continue;
                }
            }

            Long phoneOwnedId = Fc.isBlank(coreUser.getTelephone()) ? null : phoneOwners.get(coreUser.getTelephone());
            if (Fc.notNull(phoneOwnedId)) {
                if (isCover) {
                    if (Fc.notNull(coreUser.getId()) && !NumberUtil.equals(coreUser.getId(), phoneOwnedId)){
                        //如果loginID已经重复且不是一条数据的情况下，不进行覆盖也不新增
                        continue;
                    }
                    coreUser.setId(phoneOwnedId);
                }else {
                    //如果手机号重复但是不进行覆盖则去除
                    continue;
                }
            }

            userList.add(coreUser);
        }

        //list去重
        userList = userList.stream().filter(filterUser(o -> o)).collect(Collectors.toList());

        List<String> tenantCodes = userList.stream().map(CoreUser::getTenantCode).distinct().toList();
        tenantCodes.forEach(tenantCode -> {

            TenantDTO tenant = SystemCache.getTenantByCode(tenantCode);
            if (Fc.isNull(tenant)){
                throw new BusinessException(tenantCode+TENANT_NOT_EXIST);
            }
            long accountNumber = getAccountNumber(tenant.getLicenseKey());
            if (!Fc.equals(accountNumber, TENANT_ACCOUNT_NUMBER)){
                long count = coreUserDao.countByTenant(tenantCode);
                if (!NumberUtil.equals(accountNumber,-1L) && count >= accountNumber){
                    throw new BusinessException(tenant.getTenantName()+ACCOUNT_LIMIT);
                }
            }

        });

		if (Fc.isEmpty(userList)) {
			CallcenterAssert.createException(CallcenterError.Business, NO_USER_TO_IMPORT);
		}
        return coreUserDao.saveOrUpdateBatch(userList);
    }

    @Override
    public Boolean updateUsersRole(List<Long> userIds, List<Long> roleIds) {
        // tb_core_user_role 无租户列，写入/删除不会被多租户拦截器追加条件，必须先显式校验归属
        assertUsersInCurrentTenant(userIds);
        if (Fc.isNotEmpty(roleIds)) {
            assertRolesInCurrentTenant(roleIds);
        }
        coreUserRoleDao.deleteByUserIds(userIds);
        // 清除缓存
        CacheUtil.clear(CacheNames.USER_KEY);

        List<CoreUserRole> userRoles = new ArrayList<>();
        if (Fc.isNotEmpty(roleIds)) {
            userRoles = roleIds.stream()
                    .flatMap(roleId -> userIds.stream()
                            .map(userId -> {
                                CoreUserRole userRole = new CoreUserRole();
                                userRole.setRoleId(roleId);
                                userRole.setUserId(userId);
                                return userRole;
                            }))
                    .collect(Collectors.toList());
        }

        //如果修改超级用户，并且角色不包含超级用户角色，则给超级用户添加超级用户角色
        if (Fc.contains(userIds,RoleConstant.ROOT_ID) && !Fc.contains(roleIds,RoleConstant.ROOT_ID)){
            CoreUserRole userRole = new CoreUserRole();
            userRole.setUserId(RoleConstant.ROOT_ID);
            userRole.setRoleId(RoleConstant.ROOT_ID);
            userRoles.add(userRole);
        }

        //如果修改匿名用户，并且角色不包含匿名用户角色，则给匿名用户添加匿名用户角色
        if (Fc.contains(userIds,RoleConstant.ANONYMOUS_ID) && !Fc.contains(roleIds,RoleConstant.ANONYMOUS_ID)){
            CoreUserRole userRole = new CoreUserRole();
            userRole.setUserId(RoleConstant.ANONYMOUS_ID);
            userRole.setRoleId(RoleConstant.ANONYMOUS_ID);
            userRoles.add(userRole);
        }

        if (userRoles.size() > 0){
            return coreUserRoleDao.saveBatch(userRoles, userRoles.size());
        }

        return true;
    }

    @Override
    public boolean addRoleUsers(Long roleId, List<Long> userIds) {
        assertRolesInCurrentTenant(ListUtil.of(roleId));
        assertUsersInCurrentTenant(userIds);
        List<CoreUserRole> list = new ArrayList<>();
        userIds.stream().filter(Fc::notNull).distinct().forEach((userId)-> list.add(new CoreUserRole()
                .setRoleId(roleId)
                .setUserId(userId)));
        CacheUtil.clear(CacheNames.USER_KEY);
        return coreUserRoleDao.saveBatch(list);
    }

    @Override
    public boolean deleteRoleUsers(Long roleId, List<Long> userIds) {
        assertRolesInCurrentTenant(ListUtil.of(roleId));
        assertUsersInCurrentTenant(userIds);
        userIds.removeIf(userId->
                (Fc.equalsValue(roleId, RoleConstant.ROOT_ID) && Fc.equalsValue(userId,RoleConstant.ROOT_ID))
                ||
                (Fc.equalsValue(roleId, RoleConstant.ANONYMOUS_ID) && Fc.equalsValue(userId,RoleConstant.ANONYMOUS_ID)));

        CallcenterAssert.notEmpty(userIds, CallcenterError.Business, USER_ROLE_NOT_DELETE);

        CacheUtil.clear(CacheNames.USER_KEY);
        return coreUserRoleDao.deleteByRoleAndUserIds(roleId, userIds);
    }

    /**
     * 校验角色属于当前租户，防止跨租户水平越权。
     * <p>角色关联表 tb_core_user_role 不含租户列，增删关联都不会被多租户拦截器追加条件，
     * 因此必须在服务层显式校验；CoreRole 为租户实体，经 system 服务按当前租户过滤后只返回命中的角色名。</p>
     */
    private void assertRolesInCurrentTenant(Collection<Long> roleIds) {
        List<Long> distinctRoleIds = roleIds.stream().filter(Fc::notNull).distinct().toList();
        CallcenterAssert.notEmpty(distinctRoleIds, CallcenterError.Business, "角色ID不能为空");
        List<String> ownedRoleNames = SystemCache.getRoleNameByIds(distinctRoleIds);
        CallcenterAssert.isTrue(Fc.isNotEmpty(ownedRoleNames) && ownedRoleNames.size() == distinctRoleIds.size(),
                CallcenterError.Business, "角色不存在或不属于当前租户");
    }

    /**
     * 校验用户属于当前租户，防止跨租户水平越权。
     * <p>CoreUser 为租户实体，查询自动追加租户条件，数量不足即存在他租户用户ID。</p>
     */
    private void assertUsersInCurrentTenant(List<Long> userIds) {
        List<Long> distinctUserIds = userIds.stream().filter(Fc::notNull).distinct().toList();
        CallcenterAssert.notEmpty(distinctUserIds, CallcenterError.Business, "用户ID不能为空");
        long ownedCount = coreUserDao.getMapper().selectCountByQuery(
                Wrappers.getQueryWrapper().in(CoreUser::getId, distinctUserIds));
        CallcenterAssert.isTrue(ownedCount == distinctUserIds.size(),
                CallcenterError.Business, "存在不属于当前租户的用户");
    }

    @Override
    public CoreUser selectByPhone(String phone,String tenantCode) {
        return coreUserDao.selectByPhone(phone, tenantCode);
    }

	@Override
	public CoreUser selectByEmail(String email, String tenantCode) {
		return coreUserDao.selectByEmail(email, tenantCode);
	}

	@Override
    public Boolean updateLoginCount(Long id) {
        return coreUserDao.updateLoginCount(id);
    }

    /**
     * 修改用户手机号
     *
     * @author itxinfei（心飞为你飞）
     * @param userId 用户ID
     * @param phone 要修改的手机号
     * @return 是否成功
     **/
    @Override
    public boolean updatePhone(String phone, Long userId) {
        boolean is = coreUserDao.exists(Wrappers.getQueryWrapper().eq(CoreUser::getTelephone, phone).ne(CoreUser::getId, userId));
        CallcenterAssert.notTrue(is, CallcenterError.Business, MOBILE_BINGING);

        CacheUtil.clear(CacheNames.USER_KEY);
        return coreUserDao.updatePhone(userId, phone);
    }

    @Override
    public boolean updateEmail(String email, Long userId) {
        boolean is = coreUserDao.exists(Wrappers.getQueryWrapper().eq(CoreUser::getEmail, email).ne(CoreUser::getId, userId));
        CallcenterAssert.notTrue(is, CallcenterError.Business, EMAIL_BINGING);

        CacheUtil.clear(CacheNames.USER_KEY);
        return coreUserDao.updateEmail(userId, email);
    }

    @Override
    public boolean createUser(CoreUser coreUser) {

        if (coreUser.getIdType() != null && IdTypeEnum.ID_CARD.getValue().equals(coreUser.getIdType())) {
            if (Fc.isNotBlank(coreUser.getIdNo()) && !Validator.isCitizenId(coreUser.getIdNo())) {
                CallcenterAssert.createException(CallcenterError.Business, IDCARD_NOT_LEGAL);
            }
        }

        String tenantCode = Fc.toStr(coreUser.getTenantCode(), ShieldUtil.getTenantCode());
        if (tenantProperties.getEnable()) {
            if (ShieldUtil.isRoot()) {
                tenantCode = Fc.isBlank(coreUser.getTenantCode()) ? DEFAULT_TENANT_CODE : coreUser.getTenantCode();
            }
            TenantDTO tenant = SystemCache.getTenantByCode(tenantCode);
            if (Fc.isNull(tenant)) {
                // 业务拒绝用 Business(300)：与 insertBatch 的 BusinessException 同口径，便于前端按统一业务码处理；
                // 不用 NotFind(404) 与“数据未找到”混淆
                CallcenterAssert.createException(CallcenterError.Business, TENANT_NOT_EXIST);
            }
            // 配额与「租户是否存在」无关：上面的 createException 已保证走到这里租户有效，
            // 因此配额块必须在 if 外，否则单建用户永不校验（原位置是死代码，口径同 insertBatch）
            long accountNumber = getAccountNumber(tenant.getLicenseKey());
            if (!Fc.equalsValue(accountNumber, TENANT_ACCOUNT_NUMBER)) {
                long count = coreUserDao.countByTenant(tenantCode);
                if (count >= accountNumber) {
                    CallcenterAssert.createException(CallcenterError.Business, ACCOUNT_LIMIT);
                }
            }

            if (StringUtils.isNotBlank(coreUser.getTelephone())) {
                CallcenterAssert.isNull(this.selectByPhone(coreUser.getTelephone(), tenantCode), CallcenterError.Business, MOBILE_EXISTS);
            }
            CallcenterAssert.isNull(this.selectUserLoginId(coreUser.getLoginId(), tenantCode), CallcenterError.Business, LOGIN_ID_EXISTS);

            if (Fc.isNull(coreUser.getUserType())) {
                coreUser.setUserType(UserTypeEnum.USER_TYPE_SYSTEM.getValue());
            }
            CacheUtil.clear(CacheNames.USER_KEY);
        }
        // 密码统一在保存前加密，口径与 saveUser 一致：入参有密码用入参，否则用系统默认密码。
        // 不能放进上面的租户开关分支——关闭租户时会跳过加密导致明文落库
        coreUser.setPassword(DigestUtil.pwdEncrypt(
                Fc.toStr(coreUser.getPassword(), ParamCache.getString(ParamsConstants.USER_DEFAULT_PASSWORD, DefaultValConstants.DEFAULT_USER_PASSWORD))));
        return super.save(coreUser);
    }

    @Override
    public boolean updateUserInfo(LoginUserVO userVO) {
        if (userVO.getIdType() != null && IdTypeEnum.ID_CARD.getValue().equals(userVO.getIdType())) {
            if (Fc.isNotBlank(userVO.getIdNo()) && !Validator.isCitizenId(userVO.getIdNo())) {
                CallcenterAssert.createException(CallcenterError.Business, IDCARD_NOT_LEGAL);
            }
        }

        CacheUtil.clear(CacheNames.USER_KEY);
        return coreUserDao.updateUserInfo(userVO);
    }

    @Override
    public boolean updatePassword(String oldPw, String newPw) {
        CoreUser user = coreUserDao.getById(ShieldUtil.getUserIdThrow());
        if (Fc.isNull(user) || !this.validatePassword(user.getLoginId(), oldPw, user.getTenantCode())) {
            CallcenterAssert.createException(CallcenterError.Business, "原"+PASSWORD_ERROR);
        }
        CacheUtil.clear(CacheNames.USER_KEY);
        // 改密后旧 refresh 登记失效，防止旧凭证继续续期
        redisService.delete(TOKEN_REFRESH_KEY + user.getId());
        return coreUserDao.updatePassword(DigestUtil.pwdEncrypt(newPw), Collections.singletonList(user.getId()));
    }

    @Override
    public Pg<UserVO> pageByRoleId(UserByRoleBO query) {
        return coreUserDao.pageByRoleId(query);
    }

	/**
	 * 据用户id查询用户信息
	 *
	 * @param id 用户id
	 * @return 用户信息
	 */
	@Override
	public LoginUserVO userInfo(Long id) {
		return coreUserDao.userInfo(id);
	}

	/**
	 * 启用禁用用户
	 *
	 * @param id     用户id
	 * @param status 是否启用
	 * @return 是否成功
	 */
	@Override
	public boolean enable(Long id, Boolean status) {
		return coreUserDao.updateById(UpdateEntity.of(CoreUser.class).setActivationStatus(status).setId(id));
	}

	@Override
	public boolean removeTenantAll(List<String> tenantCodes) {
		corePostDao.remove(Wrappers.getQueryWrapper().in(CorePost::getTenantCode, tenantCodes));
		return coreUserDao.remove(Wrappers.getQueryWrapper().in(CoreUser::getTenantCode, tenantCodes));
	}

	@Override
	public boolean updatePasswordById(Long userId, String password) {
		CallcenterAssert.isTrue(coreUserDao.existsByField(CoreUser::getId, userId), CallcenterError.NotFind, NOT_FOUND_USER);
		// 后台重置密码同样让该用户旧 refresh 登记失效
		redisService.delete(TOKEN_REFRESH_KEY + userId);
		return coreUserDao.updatePassword(DigestUtil.pwdEncrypt(password), Collections.singletonList(userId));
	}

}
