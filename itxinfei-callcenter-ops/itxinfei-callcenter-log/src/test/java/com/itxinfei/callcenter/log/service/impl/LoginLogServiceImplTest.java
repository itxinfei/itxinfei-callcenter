package com.itxinfei.callcenter.log.service.impl;

import com.mybatisflex.core.query.QueryWrapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import com.itxinfei.callcenter.log.dbs.dao.mapper.LogLoginMapper;
import com.itxinfei.callcenter.log.dbs.entity.LogLogin;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 登录日志清理边界：保留天数换算、删除动作确实落库。
 *
 * @author itxinfei（心飞为你飞）
 */
class LoginLogServiceImplTest {

    private LogLoginMapper mapper;
    private LoginLogServiceImpl service;

    @BeforeEach
    void setUp() {
        mapper = mock(LogLoginMapper.class);
        service = new LoginLogServiceImpl();
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    @Test
    void cutoff_isExactlyRetentionDaysBeforeNow() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 30, 13, 0, 0);

        // 2026-12-30 往前 180 天 = 2026-07-03（7月余 28 + 8月31 + 9月30 + 10月31 + 11月30 + 12月30）
        assertEquals("2026-07-03 13:00:00", service.cutoff(now, 180));
        assertEquals("2026-12-29 13:00:00", service.cutoff(now, 1));
    }

    @Test
    void deleteExpired_deletesByCutoff() {
        when(mapper.deleteReal(any(QueryWrapper.class))).thenReturn(7);

        int rows = service.deleteExpired(LocalDateTime.of(2026, 12, 30, 13, 0, 0), 180);

        assertEquals(7, rows);
        verify(mapper).deleteReal(any(QueryWrapper.class));
    }

    @Test
    void deleteExpired_rejectsNonPositiveRetention() {
        assertThrows(IllegalArgumentException.class,
                () -> service.deleteExpired(LocalDateTime.now(), 0));
    }

    @Test
    void save_persistsThroughMapper() {
        LogLogin logLogin = new LogLogin();
        logLogin.setUserCode("agent001");

        service.save(logLogin);

        // mybatis-flex 的 save 固定走 insert(entity, true)
        verify(mapper).insert(logLogin, true);
    }
}
