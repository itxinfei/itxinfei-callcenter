package com.itxinfei.callcenter.user.service.impl;

import com.itxinfei.callcenter.platform.dbs.tenant.CallcenterTenantProperties;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import com.itxinfei.callcenter.platform.redis.cache.RedisService;
import com.itxinfei.callcenter.user.dbs.dao.CorePostDao;
import com.itxinfei.callcenter.user.dbs.dao.CoreUserDao;
import com.itxinfei.callcenter.user.dbs.dao.CoreUserRoleDao;
import com.itxinfei.callcenter.user.dbs.entity.CoreUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link CoreUserServiceImpl} 的删除守卫：超管（ROOT_ID）与匿名（ANONYMOUS_ID）不可删除。
 * <p>
 * 这是账号体系的最后一道防线——前端拦截只是提示，后端剔除才是硬约束；
 * 2026-12-08 的 686e76de 把前端判断从登录名 root 改为角色判断后，本测试固定住后端语义。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CoreUserServiceImplTest {

    @Mock
    private CoreUserDao coreUserDao;
    @Mock
    private CorePostDao corePostDao;
    @Mock
    private CoreUserRoleDao coreUserRoleDao;
    @Mock
    private RedisService redisService;
    @Mock
    private CallcenterTenantProperties tenantProperties;

    private CoreUserServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new CoreUserServiceImpl(coreUserDao, corePostDao, coreUserRoleDao, redisService, tenantProperties);
    }

    @Test
    void deleteNormalUsersRemovesUsersThenRoles() {
        when(coreUserDao.removeByIds(anyList())).thenReturn(true);

        assertTrue(service.deleteByIds(List.of(10L, 11L)));

        verify(coreUserDao).removeByIds(List.of(10L, 11L));
        verify(coreUserRoleDao).deleteByUserIds(List.of(10L, 11L));
    }

    @Test
    void deleteRootOnlyIsRejectedWithoutTouchingDao() {
        CallcenterException ex = assertThrows(CallcenterException.class,
                () -> service.deleteByIds(List.of(1L)));
        assertTrue(ex.getMessage().contains("超级用户和匿名用户不可删除"), "实际消息: " + ex.getMessage());

        verify(coreUserDao, never()).removeByIds(anyList());
        verify(coreUserRoleDao, never()).deleteByUserIds(anyList());
    }

    @Test
    void deleteAnonymousOnlyIsRejected() {
        assertThrows(CallcenterException.class, () -> service.deleteByIds(List.of(2L)));
        verify(coreUserDao, never()).removeByIds(anyList());
    }

    @Test
    void mixedDeleteKeepsOnlyNormalIds() {
        when(coreUserDao.removeByIds(anyList())).thenReturn(true);

        assertTrue(service.deleteByIds(List.of(1L, 10L, 2L, 12L)));

        ArgumentCaptor<List<Long>> captor = ArgumentCaptor.forClass(List.class);
        verify(coreUserDao).removeByIds(captor.capture());
        assertEquals(List.of(10L, 12L), captor.getValue(), "受保护 id 必须被剔除后再落库");
        verify(coreUserRoleDao).deleteByUserIds(List.of(10L, 12L));
    }

    @Test
    void failedUserRemovalSkipsRoleCleanup() {
        when(coreUserDao.removeByIds(anyList())).thenReturn(false);

        assertFalse(service.deleteByIds(List.of(10L)));
        verify(coreUserRoleDao, never()).deleteByUserIds(anyList());
    }

    /**
     * filterUser 去重口径（反射直调，避开 SystemCache/ParamCache 的容器依赖）：
     * <p>旧实现三元表达式优先级错乱，loginId 重复但手机为空时会被当成“不重复”保留；修复后必须丢弃。</p>
     */
    @Test
    void filterUserRejectsDuplicateLoginIdEvenWhenPhoneBlank() {
        @SuppressWarnings("unchecked")
        Predicate<CoreUser> predicate = (Predicate<CoreUser>) org.springframework.test.util.ReflectionTestUtils
                .invokeMethod(service, "filterUser", (java.util.function.Function<CoreUser, CoreUser>) o -> o);

        assertTrue(predicate.test(new CoreUser().setLoginId("u1")));
        assertFalse(predicate.test(new CoreUser().setLoginId("u1")), "loginId 重复必须丢弃（含手机为空场景）");
    }

    @Test
    void filterUserRejectsDuplicatePhone() {
        @SuppressWarnings("unchecked")
        Predicate<CoreUser> predicate = (Predicate<CoreUser>) org.springframework.test.util.ReflectionTestUtils
                .invokeMethod(service, "filterUser", (java.util.function.Function<CoreUser, CoreUser>) o -> o);

        assertTrue(predicate.test(new CoreUser().setLoginId("u1").setTelephone("13800138000")));
        assertFalse(predicate.test(new CoreUser().setLoginId("u2").setTelephone("13800138000")), "手机号重复必须丢弃");
    }
}
