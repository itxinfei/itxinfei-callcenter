package com.itxinfei.callcenter.aster.controller;

import com.itxinfei.callcenter.aster.pojo.vo.media.VoiceFileVO;
import com.itxinfei.callcenter.aster.service.ICallVoiceFileService;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.resource.api.dto.FileDTO;
import com.itxinfei.callcenter.resource.api.feign.FileClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 批 81：语音库试听改走 aster 受控端点后的越权守卫。
 *
 * <p>归属校验由 {@code callVoiceFileService.detail} 承载（{@code CallVoiceFileDO} 继承
 * {@code TenantEntity}，查询自带租户条件）；本测试锁定「查不到记录 / 无音频字节时
 * 不得触碰文件服务」的契约，防回归成明文直连文件服务。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@ExtendWith(MockitoExtension.class)
class VoiceFileContentTest {

    @Mock
    private ICallVoiceFileService callVoiceFileService;

    @Mock
    private FileClient fileClient;

    @InjectMocks
    private VoiceFileController controller;

    private static VoiceFileVO voice(Long id, Long fileId) {
        VoiceFileVO vo = new VoiceFileVO();
        vo.setId(id);
        vo.setName("排队音");
        vo.setFileId(fileId);
        vo.setFormat("mp3");
        return vo;
    }

    private static FileDTO audio(String name, String type, byte[] bytes) {
        FileDTO dto = new FileDTO();
        dto.setName(name);
        dto.setFileType(type);
        dto.setContent(bytes);
        return dto;
    }

    /** 跨租户时 detail 因租户过滤查不到 → 直接失败，且绝不向文件服务要字节 */
    @Test
    void crossTenantVoiceCannotReadContent() {
        when(callVoiceFileService.detail(7L)).thenReturn(null);

        assertThrows(CallcenterException.class,
                () -> controller.content(7L, new MockHttpServletResponse()));
        verifyNoInteractions(fileClient);
    }

    /** 记录存在但没有关联文件标识 → 失败，不得猜测文件 */
    @Test
    void voiceWithoutFileRefIsRejected() {
        when(callVoiceFileService.detail(8L)).thenReturn(voice(8L, null));

        assertThrows(CallcenterException.class,
                () -> controller.content(8L, new MockHttpServletResponse()));
        verifyNoInteractions(fileClient);
    }

    /** 文件服务返回空字节 → 失败，不写半截流 */
    @Test
    void emptyAudioBytesAreRejected() {
        when(callVoiceFileService.detail(9L)).thenReturn(voice(9L, 2138564111164223488L));
        when(fileClient.getFileDetail(2138564111164223488L))
                .thenReturn(R.data(audio("x.mp3", "mp3", new byte[0])));

        assertThrows(CallcenterException.class,
                () -> controller.content(9L, new MockHttpServletResponse()));
    }

    /** 正常链路：字节与 MIME 正确写出，头里带 inline 文件名 */
    @Test
    void audioBytesAreWrittenWithAudioMime() throws Exception {
        when(callVoiceFileService.detail(10L)).thenReturn(voice(10L, 2138564111164223488L));
        byte[] bytes = {1, 2, 3, 4};
        when(fileClient.getFileDetail(2138564111164223488L))
                .thenReturn(R.data(audio("排队音.mp3", "mp3", bytes)));

        MockHttpServletResponse response = new MockHttpServletResponse();
        controller.content(10L, response);

        assertArrayEquals(bytes, response.getContentAsByteArray());
        assertEquals("audio/mpeg", response.getContentType());
        assertTrue(response.getHeader("Content-Disposition").contains("inline"));
    }

    /** 认不出的类型回落 octet-stream，不把 MIME 交给浏览器猜 */
    @Test
    void unknownTypeFallsBackToOctetStream() throws Exception {
        when(callVoiceFileService.detail(11L)).thenReturn(voice(11L, 2138564111164223489L));
        when(fileClient.getFileDetail(2138564111164223489L))
                .thenReturn(R.data(audio("a.bin", "bin", new byte[]{9})));

        MockHttpServletResponse response = new MockHttpServletResponse();
        controller.content(11L, response);

        assertEquals("application/octet-stream", response.getContentType());
        assertEquals(1, response.getContentLength());
    }

    /**
     * O-1：fileType 认不出时按路径后缀兜底，gsm 拿得到 audio/gsm；
     * 与 CDR 录音端点共用 MediaContentType，同一份文件两个入口必须同口径。
     */
    @Test
    void mimeTypeFallsBackToPathAndRecognizesGsm() throws Exception {
        when(callVoiceFileService.detail(12L)).thenReturn(voice(12L, 2138564111164223490L));
        FileDTO dto = audio("提示音.gsm", null, new byte[]{1, 2});
        dto.setPath("/data/voice/2138564111164223490.gsm");
        when(fileClient.getFileDetail(2138564111164223490L)).thenReturn(R.data(dto));

        MockHttpServletResponse response = new MockHttpServletResponse();
        controller.content(12L, response);

        assertEquals("audio/gsm", response.getContentType());
        assertArrayEquals(new byte[]{1, 2}, response.getContentAsByteArray());
    }

    /**
     * Asterisk 的 sln 系列是裸 PCM，没有公认 MIME——两端一律保留 octet-stream，
     * 不虚构类型误导播放器（交字节本身决定怎么解）。
     */
    @Test
    void slnPcmStaysOctetStream() throws Exception {
        when(callVoiceFileService.detail(13L)).thenReturn(voice(13L, 2138564111164223491L));
        FileDTO dto = audio("rec.sln16", "sln16", new byte[]{3, 4});
        dto.setPath("/data/recording/rec.sln16");
        when(fileClient.getFileDetail(2138564111164223491L)).thenReturn(R.data(dto));

        MockHttpServletResponse response = new MockHttpServletResponse();
        controller.content(13L, response);

        assertEquals("application/octet-stream", response.getContentType());
    }
}
