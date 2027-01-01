package com.itxinfei.callcenter.aster.monitor.alert;

import com.itxinfei.callcenter.aster.config.CallcenterAlertProperties;
import com.itxinfei.callcenter.platform.util.support.mail.MailHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * 通知通道口径：未配置即静默跳过，发送失败不抛给采样任务。
 *
 * @author itxinfei（心飞为你飞）
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AlertDispatcherTest {

    @Mock
    private MailHelper mailHelper;

    private AlertMetric.Sample sample() {
        return new AlertMetric.Sample(AlertMetric.DISK_USAGE, 91.5D, 85D, false, "各挂载点取最大");
    }

    @Test
    void blankChannelsDoNothingWithoutError() {
        CallcenterAlertProperties properties = new CallcenterAlertProperties();
        AlertDispatcher dispatcher = new AlertDispatcher(mailHelper, properties);

        assertDoesNotThrow(() -> dispatcher.dispatch(sample(), false));
        verifyNoInteractions(mailHelper);
    }

    @Test
    void mailFailureIsSwallowed() {
        CallcenterAlertProperties properties = new CallcenterAlertProperties();
        properties.setEmailTo("ops@example.com");
        org.mockito.Mockito.doThrow(new IllegalStateException("邮件配置不完整"))
                .when(mailHelper).sendText(anyString(), anyString(), anyString());
        AlertDispatcher dispatcher = new AlertDispatcher(mailHelper, properties);

        assertDoesNotThrow(() -> dispatcher.dispatch(sample(), false));
    }

    @Test
    void mailSubjectAndContentCarryMetricAndHandlePath() {
        CallcenterAlertProperties properties = new CallcenterAlertProperties();
        properties.setEmailTo("ops@example.com");
        AlertDispatcher dispatcher = new AlertDispatcher(mailHelper, properties);

        dispatcher.dispatch(sample(), false);

        ArgumentCaptor<String> subject = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> content = ArgumentCaptor.forClass(String.class);
        verify(mailHelper).sendText(anyString(), subject.capture(), content.capture());
        assertTrue(subject.getValue().contains(AlertMetric.DISK_USAGE), "主题要带指标名");
        assertTrue(content.getValue().contains("/monitor/realtime"), "正文要带处置入口");
        assertTrue(content.getValue().contains("91.5"), "正文要带当前值");
    }
}
