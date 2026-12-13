package com.itxinfei.callcenter.system.service.tenant.impl;

import com.itxinfei.callcenter.platform.exception.CallcenterException;
import com.itxinfei.callcenter.platform.exception.CallcenterFeignException;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.system.dbs.dao.dict.CoreDictDao;
import com.itxinfei.callcenter.system.dbs.dao.org.CoreOrgDao;
import com.itxinfei.callcenter.system.dbs.dao.role.CoreRoleDao;
import com.itxinfei.callcenter.system.dbs.dao.role.CoreRoleFunctionDao;
import com.itxinfei.callcenter.system.dbs.dao.tenant.CoreTenantDao;
import com.itxinfei.callcenter.system.dbs.entity.tenant.CoreTenant;
import com.itxinfei.callcenter.system.api.tenant.TenantDeleteGuard;
import com.itxinfei.callcenter.system.support.SpringUtilStub;
import com.itxinfei.callcenter.user.api.feign.UserClient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static com.itxinfei.callcenter.platform.dbs.tenant.TenantConstant.DEFAULT_TENANT_CODE;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link TenantServiceImpl#removeByIds(List)} 的守卫与顺序：
 * <ul>
 *   <li>平台默认租户、未停用租户一律拒绝</li>
 *   <li>远端用户/岗位数据先删且失败即中止：本地数据保持原样可安全重试</li>
 *   <li>远端成功后才在同一事务内删本地多表，不再串行裸删</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TenantServiceImplTest {

    @Mock
    private CoreTenantDao tenantDao;
    @Mock
    private CoreOrgDao orgDao;
    @Mock
    private CoreRoleDao roleDao;
    @Mock
    private com.itxinfei.callcenter.system.dbs.dao.role.CoreFunctionDao functionDao;
    @Mock
    private CoreRoleFunctionDao roleFunctionDao;
    @Mock
    private CoreDictDao dictDao;
    @Mock
    private UserClient userClient;
    @Mock
    private TenantLocalDataRemover localDataRemover;
    @Mock
    private ObjectProvider<TenantDeleteGuard> tenantDeleteGuard;

    private TenantServiceImpl service;

    @BeforeAll
    static void installSpringUtil() {
        // CacheUtil 静态块依赖 Spring 容器，必须在任何 CacheUtil 引用前注入
        SpringUtilStub.install();
    }

    @BeforeEach
    void setUp() {
        service = new TenantServiceImpl(tenantDao, orgDao, roleDao, functionDao, roleFunctionDao,
                dictDao, userClient, localDataRemover, tenantDeleteGuard);
    }

    private CoreTenant tenant(Long id, String tenantCode, Integer enabled) {
        CoreTenant tenant = new CoreTenant();
        tenant.setId(id);
        tenant.setTenantCode(tenantCode);
        tenant.setEnabled(enabled);
        return tenant;
    }

    @Test
    void removeByIds_defaultTenantIsRejected() {
        when(tenantDao.getById(1L)).thenReturn(tenant(1L, DEFAULT_TENANT_CODE, 0));
        when(tenantDeleteGuard.getIfAvailable()).thenReturn(null);

        CallcenterException ex = assertThrows(CallcenterException.class,
                () -> service.removeByIds(List.of(1L)));
        assertTrue(ex.getMessage().contains("默认租户"), "实际消息: " + ex.getMessage());

        verify(userClient, never()).removeTenantAll(anyList());
        verify(localDataRemover, never()).remove(anyList(), anyList());
    }

    @Test
    void removeByIds_enabledTenantIsRejected() {
        when(tenantDao.getById(2L)).thenReturn(tenant(2L, "t_demo", 1));
        when(tenantDeleteGuard.getIfAvailable()).thenReturn(null);

        CallcenterException ex = assertThrows(CallcenterException.class,
                () -> service.removeByIds(List.of(2L)));
        assertTrue(ex.getMessage().contains("停用"), "实际消息: " + ex.getMessage());

        verify(userClient, never()).removeTenantAll(anyList());
    }

    @Test
    void removeByIds_remoteFailureKeepsLocalDataUntouched() {
        when(tenantDao.getById(3L)).thenReturn(tenant(3L, "t_demo", 0));
        when(tenantDeleteGuard.getIfAvailable()).thenReturn(null);
        // R.status 内部会读 Spring 配置，必须先在 stubbing 之外构造，否则打断 Mockito stubbing 链
        R<Boolean> remoteFailed = R.<Boolean>builder().status(false).code(-1).message("操作失败").build();
        when(userClient.removeTenantAll(List.of("t_demo"))).thenReturn(remoteFailed);

        assertThrows(CallcenterFeignException.class, () -> service.removeByIds(List.of(3L)));

        verify(localDataRemover, never()).remove(anyList(), anyList());
    }

    @Test
    void removeByIds_remoteSuccessThenLocalDataRemovedInTransaction() {
        when(tenantDao.getById(4L)).thenReturn(tenant(4L, "t_demo", 0));
        when(tenantDeleteGuard.getIfAvailable()).thenReturn(null);
        // 真实远端契约：removeTenantAll 返回 R.status(boolean)，成功时 data=null、status=true
        R<Boolean> remoteOk = R.<Boolean>status(Boolean.TRUE);
        when(userClient.removeTenantAll(List.of("t_demo"))).thenReturn(remoteOk);
        when(localDataRemover.remove(List.of(4L), List.of("t_demo"))).thenReturn(true);

        assertTrue(service.removeByIds(List.of(4L)));

        verify(localDataRemover).remove(List.of(4L), List.of("t_demo"));
    }

    @Test
    void removeByIds_idempotentWhenAllAlreadyGone() {
        when(tenantDao.getById(6L)).thenReturn(null);
        when(localDataRemover.remove(List.of(6L), List.of())).thenReturn(false);

        // 重复删除 / 已逻辑删：幂等成功，不再抛 505（D-T9-07）
        assertTrue(service.removeByIds(List.of(6L)));

        verify(userClient, never()).removeTenantAll(anyList());
    }

    @Test
    void removeByIds_blankTenantCodeSkipsRemoteButStillRemovesLocal() {
        when(tenantDao.getById(5L)).thenReturn(tenant(5L, " ", 0));
        when(tenantDeleteGuard.getIfAvailable()).thenReturn(null);
        when(localDataRemover.remove(List.of(5L), List.of())).thenReturn(false);

        assertFalse(service.removeByIds(List.of(5L)));

        verify(userClient, never()).removeTenantAll(anyList());
    }
}
