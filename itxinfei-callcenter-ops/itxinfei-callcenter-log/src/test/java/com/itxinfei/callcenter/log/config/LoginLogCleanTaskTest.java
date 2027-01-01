package com.itxinfei.callcenter.log.config;

import org.junit.jupiter.api.Test;
import com.itxinfei.callcenter.log.properties.LoginLogCleanProperties;
import com.itxinfei.callcenter.log.service.LoginLogService;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * @author itxinfei（心飞为你飞）
 */
class LoginLogCleanTaskTest {

    private final LoginLogService loginLogService = mock(LoginLogService.class);

    private LoginLogCleanTask task(boolean enabled) {
        LoginLogCleanProperties properties = new LoginLogCleanProperties();
        properties.setEnabled(enabled);
        return new LoginLogCleanTask(loginLogService, properties);
    }

    @Test
    void clean_skippedWhenDisabled() {
        task(false).clean();

        verify(loginLogService, never()).deleteExpired(any(), anyInt());
    }

    @Test
    void clean_usesConfiguredRetentionDays() {
        LoginLogCleanProperties properties = new LoginLogCleanProperties();
        properties.setRetentionDays(180);
        new LoginLogCleanTask(loginLogService, properties).clean();

        verify(loginLogService).deleteExpired(any(), eq(180));
    }

    @Test
    void clean_swallowsFailureSoNextRoundStillRuns() {
        doThrow(new RuntimeException("db down")).when(loginLogService).deleteExpired(any(), anyInt());

        // 清理失败只记日志，不把异常抛给调度器
        task(true).clean();
    }
}
