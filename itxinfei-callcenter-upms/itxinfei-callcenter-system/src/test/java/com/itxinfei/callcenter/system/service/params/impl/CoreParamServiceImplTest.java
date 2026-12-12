package com.itxinfei.callcenter.system.service.params.impl;

import com.itxinfei.callcenter.platform.exception.CallcenterException;
import com.itxinfei.callcenter.platform.redis.cache.CacheUtil;
import com.itxinfei.callcenter.system.dbs.dao.params.CoreParamsDao;
import com.itxinfei.callcenter.system.dbs.entity.params.CoreParam;
import com.itxinfei.callcenter.system.support.SpringUtilStub;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Map;

import static com.itxinfei.callcenter.common.constants.CacheNames.PARAM_KEY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link CoreParamServiceImpl}：参数编码唯一性守卫与「改参数必清缓存」语义。
 * <p>
 * 参数被 {@code ParamCache} 全量缓存在 Redis，任何增删改漏清缓存都会让后台改动「不生效」，
 * 这里把 clear(PARAM_KEY) 逐个动作钉住。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CoreParamServiceImplTest {

    @Mock
    private CoreParamsDao coreParamsDao;

    private CoreParamServiceImpl service;

    @BeforeAll
    static void installSpringUtil() {
        // CacheUtil 静态块依赖 Spring 容器，必须在任何 CacheUtil 引用前注入
        SpringUtilStub.install();
    }

    @BeforeEach
    void setUp() {
        service = new CoreParamServiceImpl(coreParamsDao);
    }

    private CoreParam param(String code) {
        CoreParam param = new CoreParam();
        param.setCode(code);
        return param;
    }

    @Test
    void create_duplicateCodeIsRejected() {
        when(coreParamsDao.existsByField(any(), anyString())).thenReturn(true);

        CallcenterException ex = assertThrows(CallcenterException.class, () -> service.create(param("IS_REGISTER")));
        assertTrue(ex.getMessage().contains("编码已存在"), "实际消息: " + ex.getMessage());

        verify(coreParamsDao, never()).save(any());
    }

    @Test
    void create_savesAndReturnsId() {
        when(coreParamsDao.existsByField(any(), anyString())).thenReturn(false);
        doAnswer(inv -> {
            ((CoreParam) inv.getArgument(0)).setId(7L);
            return true;
        }).when(coreParamsDao).save(any());

        try (MockedStatic<CacheUtil> cache = mockStatic(CacheUtil.class)) {
            Long id = service.create(param("IS_REGISTER"));

            assertEquals(7L, id);
            verify(coreParamsDao).save(any());
            cache.verify(() -> CacheUtil.clear(PARAM_KEY));
        }
    }

    @Test
    void updateById_clearsCacheThenUpdates() {
        try (MockedStatic<CacheUtil> cache = mockStatic(CacheUtil.class)) {
            service.updateById(param("IS_REGISTER"));

            verify(coreParamsDao).updateById(any());
            cache.verify(() -> CacheUtil.clear(PARAM_KEY));
        }
    }

    @Test
    void removeByIds_clearsCacheThenRemoves() {
        try (MockedStatic<CacheUtil> cache = mockStatic(CacheUtil.class)) {
            service.removeByIds(List.of(1L, 2L));

            verify(coreParamsDao).removeByIds(List.of(1L, 2L));
            cache.verify(() -> CacheUtil.clear(PARAM_KEY));
        }
    }

    @Test
    void selectByCode_delegatesToDao() {
        when(coreParamsDao.selectValueByCode("IS_REGISTER")).thenReturn("true");

        assertEquals("true", service.selectByCode("IS_REGISTER"));
    }

    @Test
    void pageByMap_delegatesToDao() {
        Map<String, Object> query = Map.of("code", "IS_REGISTER");
        // dao.pg 返回 null 时透传（真实分页由 mybatis-flex 完成）
        service.pageByMap(query);

        // pg 有 QueryWrapper / Map 两个重载，按实现传入的 QueryWrapper 精确匹配
        verify(coreParamsDao).pg(any(com.mybatisflex.core.query.QueryWrapper.class));
    }
}
