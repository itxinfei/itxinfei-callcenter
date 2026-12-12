package com.itxinfei.callcenter.system.service.dict.impl;

import cn.hutool.core.lang.tree.Tree;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import com.itxinfei.callcenter.platform.redis.cache.CacheUtil;
import com.itxinfei.callcenter.platform.util.WebUtil;
import com.itxinfei.callcenter.system.dbs.dao.dict.CoreDictDao;
import com.itxinfei.callcenter.system.dbs.dao.dict.CoreDictTypeDao;
import com.itxinfei.callcenter.system.dbs.entity.dict.CoreDict;
import com.itxinfei.callcenter.system.dbs.entity.dict.CoreDictType;
import com.itxinfei.callcenter.system.support.SpringUtilStub;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static com.itxinfei.callcenter.common.constants.CacheNames.DICT_KEY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link CoreDictServiceImpl} 的守卫与类型转换：
 * <ul>
 *   <li>保存：字典类型必须存在；新增/编辑的编码冲突判定（编辑排除自身）</li>
 *   <li>停用/删除：存在子级时拒绝，防止留下孤儿数据</li>
 *   <li>dictSelect：树节点 value 按 Boolean > Integer > String 智能转换并递归子树</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CoreDictServiceImplTest {

    @Mock
    private CoreDictDao dictDao;
    @Mock
    private CoreDictTypeDao dictTypeDao;

    private CoreDictServiceImpl service;

    @BeforeAll
    static void installSpringUtil() {
        // CacheUtil 静态块依赖 Spring 容器，必须在任何 CacheUtil 引用前注入
        SpringUtilStub.install();
    }

    @BeforeEach
    void setUp() {
        service = new CoreDictServiceImpl(dictDao, dictTypeDao);
    }

    private CoreDict dict(Long id, String typeCode, String code) {
        CoreDict dict = new CoreDict();
        dict.setId(id);
        dict.setDictTypeCode(typeCode);
        dict.setCode(code);
        return dict;
    }

    private void dictTypeExists() {
        when(dictTypeDao.existsByField(any(), anyString())).thenReturn(true);
    }

    @Test
    void saveDict_typeMissingIsRejected() {
        when(dictTypeDao.existsByField(any(), anyString())).thenReturn(false);

        CallcenterException ex = assertThrows(CallcenterException.class,
                () -> service.saveDict(dict(null, "sys_status", "on")));
        assertTrue(ex.getMessage().contains("字典类型"), "实际消息: " + ex.getMessage());

        verify(dictDao, never()).saveOrUpdate(any());
    }

    @Test
    void saveDict_createDuplicateCodeIsRejected() {
        dictTypeExists();
        when(dictDao.getByDictTypeCode("sys_status", "on")).thenReturn(dict(8L, "sys_status", "on"));

        CallcenterException ex = assertThrows(CallcenterException.class,
                () -> service.saveDict(dict(null, "sys_status", "on")));
        assertTrue(ex.getMessage().contains("编码已存在"), "实际消息: " + ex.getMessage());

        verify(dictDao, never()).saveOrUpdate(any());
    }

    @Test
    void saveDict_createFillsDefaultsAndSaves() {
        dictTypeExists();
        when(dictDao.getByDictTypeCode("sys_status", "on")).thenReturn(null);
        // mybatis-flex 保存时会回填主键，这里模拟同样的行为
        doAnswer(inv -> {
            ((CoreDict) inv.getArgument(0)).setId(99L);
            return true;
        }).when(dictDao).saveOrUpdate(any());

        try (MockedStatic<CacheUtil> cache = mockStatic(CacheUtil.class)) {
            Long id = service.saveDict(dict(null, "sys_status", "on"));

            assertEquals(99L, id, "应返回回填后的主键");

            ArgumentCaptor<CoreDict> captor = ArgumentCaptor.forClass(CoreDict.class);
            verify(dictDao).saveOrUpdate(captor.capture());
            CoreDict saved = captor.getValue();
            assertEquals("zh-CN", saved.getLocale(), "未传 locale 应默认中文");
            assertEquals(Boolean.FALSE, saved.getIsStop(), "未传 isStop 应默认启用");
            assertEquals(-1L, saved.getParentId(), "未传 parentId 应挂到顶层");
            cache.verify(() -> CacheUtil.clear(DICT_KEY));
        }
    }

    @Test
    void saveDict_updateKeepsOwnCode() {
        dictTypeExists();
        // 编辑时查到同编码记录就是自己 → 不算冲突
        when(dictDao.getByDictTypeCode("sys_status", "on")).thenReturn(dict(1L, "sys_status", "on"));

        try (MockedStatic<CacheUtil> ignored = mockStatic(CacheUtil.class)) {
            service.saveDict(dict(1L, "sys_status", "on"));
        }

        verify(dictDao).saveOrUpdate(any());
    }

    @Test
    void saveDict_updateTakesOthersCodeIsRejected() {
        dictTypeExists();
        when(dictDao.getByDictTypeCode("sys_status", "on")).thenReturn(dict(2L, "sys_status", "on"));

        CallcenterException ex = assertThrows(CallcenterException.class,
                () -> service.saveDict(dict(1L, "sys_status", "on")));
        assertTrue(ex.getMessage().contains("编码已存在"), "实际消息: " + ex.getMessage());

        verify(dictDao, never()).saveOrUpdate(any());
    }

    @Test
    void stopDict_withEnabledChildIsRejected() {
        when(dictDao.existsByParentIdNoStop(1L)).thenReturn(true);

        CallcenterException ex = assertThrows(CallcenterException.class, () -> service.stopDict(1L, true));
        assertTrue(ex.getMessage().contains("存在启用的下级字典"), "实际消息: " + ex.getMessage());

        verify(dictDao, never()).stop(eq(1L), anyBoolean());
    }

    @Test
    void stopDict_withoutChildClearsCacheAndStops() {
        when(dictDao.existsByParentIdNoStop(1L)).thenReturn(false);

        try (MockedStatic<CacheUtil> cache = mockStatic(CacheUtil.class)) {
            service.stopDict(1L, true);

            verify(dictDao).stop(1L, true);
            cache.verify(() -> CacheUtil.clear(DICT_KEY));
        }
    }

    @Test
    void removeByIds_withChildIsRejected() {
        when(dictDao.existsByParentIds(anyList())).thenReturn(true);

        CallcenterException ex = assertThrows(CallcenterException.class, () -> service.removeByIds(List.of(1L)));
        assertTrue(ex.getMessage().contains("请先删除子级"), "实际消息: " + ex.getMessage());

        verify(dictDao, never()).removeRealByIds(anyList());
    }

    @Test
    void removeByIds_withoutChildRemovesReally() {
        when(dictDao.existsByParentIds(anyList())).thenReturn(false);

        try (MockedStatic<CacheUtil> cache = mockStatic(CacheUtil.class)) {
            service.removeByIds(List.of(1L, 2L));

            verify(dictDao).removeRealByIds(List.of(1L, 2L));
            cache.verify(() -> CacheUtil.clear(DICT_KEY));
        }
    }

    @Test
    void dictSelect_convertsValueTypesRecursively() {
        Tree<Long> root = new Tree<>();
        root.put("value", "true");
        Tree<Long> child = new Tree<>();
        child.put("value", "12");
        Tree<Long> grand = new Tree<>();
        grand.put("value", "abc");
        child.setChildren(List.of(grand));
        root.setChildren(List.of(child));
        when(dictDao.dictSelect("sys_status")).thenReturn(List.of(root));

        List<Tree<Long>> result = service.dictSelect("sys_status");

        assertEquals(Boolean.TRUE, result.get(0).get("value"), "true 应转为 Boolean");
        assertEquals(12, result.get(0).getChildren().get(0).get("value"), "12 应转为 Integer");
        assertEquals("abc", result.get(0).getChildren().get(0).getChildren().get(0).get("value"), "普通字符串保持原样");
    }

    @Test
    void dictSelect_keepsNonStringValueUntouched() {
        Tree<Long> root = new Tree<>();
        root.put("value", 3.14);
        when(dictDao.dictSelect("sys_rate")).thenReturn(List.of(root));

        List<Tree<Long>> result = service.dictSelect("sys_rate");

        assertEquals(3.14, result.get(0).get("value"), "非字符串值不该被转换");
    }

    @Test
    void dictSelect_nullTreeIsSafe() {
        when(dictDao.dictSelect("empty")).thenReturn(null);

        assertNull(service.dictSelect("empty"), "null 树应安全返回 null");
    }

    @Test
    void listByTypeCode_defaultsToChineseWithoutRequest() {
        service.listByTypeCode("sys_status");

        // 无 web 上下文时 WebUtil.getRequest() 返回 null，locale 回落中文
        verify(dictDao).listSelect("sys_status", "zh-CN");
    }

    @Test
    void listByTypeCode_readsLocaleFromHeader() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("Accept-Language")).thenReturn("en-US");

        try (MockedStatic<WebUtil> web = mockStatic(WebUtil.class)) {
            web.when(WebUtil::getRequest).thenReturn(request);

            service.listByTypeCode("sys_status");

            verify(dictDao).listSelect("sys_status", "en-US");
        }
    }
}
