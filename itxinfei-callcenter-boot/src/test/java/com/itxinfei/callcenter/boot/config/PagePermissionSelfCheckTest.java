package com.itxinfei.callcenter.boot.config;

import com.itxinfei.callcenter.system.dbs.dao.role.CoreFunctionDao;
import com.itxinfei.callcenter.system.dbs.dao.role.mapper.CoreFunctionMapper;
import com.mybatisflex.core.query.QueryWrapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link PagePermissionSelfCheck} 的启动自检口径：
 * <ul>
 *   <li>库里一条页面功能码都没有时只查总数，不再逐个查关键页（直接 return）</li>
 *   <li>有页面码时逐个核对 5 个关键页</li>
 *   <li>库异常只记日志不阻断启动</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PagePermissionSelfCheckTest {

    @Mock
    private CoreFunctionDao functionDao;
    @Mock
    private CoreFunctionMapper mapper;

    private PagePermissionSelfCheck selfCheck;

    @BeforeEach
    void setUp() {
        when(functionDao.getMapper()).thenReturn(mapper);
        selfCheck = new PagePermissionSelfCheck(functionDao);
    }

    @Test
    void noPageCodes_onlyCountsAndSkipsKeyPageLookup() {
        when(mapper.selectCountByQuery(any(QueryWrapper.class))).thenReturn(0L);

        assertDoesNotThrow(() -> selfCheck.check());

        // countPages 一次；total==0 提前返回，exists 不再执行
        verify(mapper, times(1)).selectCountByQuery(any(QueryWrapper.class));
    }

    @Test
    void allKeyPagesPresent_checksCountThenEachRequiredPage() {
        // 第 1 次是总数，之后 5 次是关键页存在性
        when(mapper.selectCountByQuery(any(QueryWrapper.class)))
                .thenReturn(5L)
                .thenReturn(1L, 1L, 1L, 1L, 1L);

        assertDoesNotThrow(() -> selfCheck.check());

        verify(mapper, times(6)).selectCountByQuery(any(QueryWrapper.class));
    }

    @Test
    void missingKeyPage_stillCompletesWithoutThrowing() {
        when(mapper.selectCountByQuery(any(QueryWrapper.class)))
                .thenReturn(5L)
                .thenReturn(1L, 0L, 1L, 1L, 1L);

        assertDoesNotThrow(() -> selfCheck.check());

        verify(mapper, times(6)).selectCountByQuery(any(QueryWrapper.class));
    }

    @Test
    void daoFailureIsSwallowed() {
        when(mapper.selectCountByQuery(any(QueryWrapper.class)))
                .thenThrow(new RuntimeException("数据库连不上"));

        // 自检失败不阻断启动
        assertDoesNotThrow(() -> selfCheck.check());
    }
}
