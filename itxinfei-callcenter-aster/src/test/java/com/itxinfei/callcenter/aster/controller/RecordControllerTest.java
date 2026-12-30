package com.itxinfei.callcenter.aster.controller;

import com.itxinfei.callcenter.aster.service.ICallInfoService;
import com.itxinfei.callcenter.aster.support.RecordUploadFailCounter;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.resource.api.feign.FileClient;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link RecordController} 录音回传入口的访问控制契约（DEC-14：来源白名单 + 共享令牌双因子）。
 *
 * <p>关键口径：{@code asterisk.record.token} 留空时维持历史行为（仅来源白名单）；
 * 一旦配置，IP 白名单与 {@code X-Record-Token} 必须同时通过，防止白名单成为唯一的门。</p>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RecordControllerTest {

    private static final String RID = "6b08463d051a3438ef6a6266";
    private static final String ALLOWED_IP = "192.168.20.88";
    private static final String TOKEN = "dev-record-token-2026";

    @Mock
    private FileClient fileClient;
    @Mock
    private ICallInfoService callInfoService;
    @Mock
    private RecordUploadFailCounter failCounter;
    @Mock
    private HttpServletRequest request;

    private RecordController controller;

    @BeforeEach
    void setUp() {
        controller = new RecordController(fileClient, callInfoService, failCounter);
        ReflectionTestUtils.setField(controller, "allowIps", ALLOWED_IP);
        ReflectionTestUtils.setField(controller, "trustedProxies", "");
        // @Value 字段不会自动注入，手动给默认值（与 yml 缺省一致）
        ReflectionTestUtils.setField(controller, "maxFileSize", 67108864L);
        when(request.getRemoteAddr()).thenReturn(ALLOWED_IP);
    }

    private MockMultipartFile file() {
        return new MockMultipartFile("file", "rec.wav", "audio/wav", new byte[]{1, 2, 3});
    }

    private void mockUploadOk() {
        when(callInfoService.getUploadedFileId(RID)).thenReturn(null);
        when(fileClient.uploadByte(any(byte[].class), anyString())).thenReturn(R.data(100L));
    }

    @Test
    void tokenNotConfigured_allowByIpOnly() {
        mockUploadOk();

        R<Void> r = controller.upload(RID, file(), request);

        assertTrue(r.isStatus());
        verify(fileClient).uploadByte(any(byte[].class), anyString());
        verify(callInfoService).saveFile(100L, RID);
    }

    @Test
    void tokenConfigured_correctHeaderAllowed() {
        ReflectionTestUtils.setField(controller, "recordToken", TOKEN);
        when(request.getHeader("X-Record-Token")).thenReturn(TOKEN);
        mockUploadOk();

        R<Void> r = controller.upload(RID, file(), request);

        assertTrue(r.isStatus());
        verify(callInfoService).saveFile(100L, RID);
    }

    @Test
    void tokenConfigured_wrongHeaderRejected() {
        ReflectionTestUtils.setField(controller, "recordToken", TOKEN);
        when(request.getHeader("X-Record-Token")).thenReturn("wrong-token");

        R<Void> r = controller.upload(RID, file(), request);

        assertFalse(r.isStatus());
        assertEquals("录音回传令牌错误", r.getMessage());
        verifyNoInteractions(fileClient);
        verify(failCounter).increment(RecordUploadFailCounter.REASON_TOKEN_INVALID);
    }

    @Test
    void tokenConfigured_missingHeaderRejected() {
        ReflectionTestUtils.setField(controller, "recordToken", TOKEN);
        when(request.getHeader("X-Record-Token")).thenReturn(null);

        R<Void> r = controller.upload(RID, file(), request);

        assertFalse(r.isStatus());
        assertEquals("录音回传令牌错误", r.getMessage());
        verifyNoInteractions(fileClient);
    }

    @Test
    void ipNotAllowed_rejectedEvenWithToken() {
        ReflectionTestUtils.setField(controller, "recordToken", TOKEN);
        when(request.getRemoteAddr()).thenReturn("10.9.9.9");
        when(request.getHeader("X-Record-Token")).thenReturn(TOKEN);

        R<Void> r = controller.upload(RID, file(), request);

        assertFalse(r.isStatus());
        assertEquals("来源不允许", r.getMessage());
        verifyNoInteractions(fileClient);
        verify(failCounter).increment(RecordUploadFailCounter.REASON_SOURCE_DENIED);
    }

    @Test
    void markFail_acceptsKnownReasonAndCounts() {
        R<Void> r = controller.markFail(RecordUploadFailCounter.REASON_REUPLOAD_FAILED, request);

        assertTrue(r.isStatus());
        verify(failCounter).increment(RecordUploadFailCounter.REASON_REUPLOAD_FAILED);
    }

    @Test
    void markFail_rejectsUnknownReasonWithoutCounting() {
        R<Void> r = controller.markFail("NOT_A_REASON", request);

        assertFalse(r.isStatus());
        assertEquals("未知失败原因", r.getMessage());
        verifyNoInteractions(failCounter);
    }

    @Test
    void markFail_rejectsDisallowedSource() {
        when(request.getRemoteAddr()).thenReturn("10.9.9.9");

        R<Void> r = controller.markFail(RecordUploadFailCounter.REASON_STORAGE_FAILED, request);

        assertFalse(r.isStatus());
        assertEquals("来源不允许", r.getMessage());
        verifyNoInteractions(failCounter);
    }
}
