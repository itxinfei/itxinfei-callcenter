package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.dbs.dao.agent.CallAgentDao;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CdrDao;
import com.itxinfei.callcenter.aster.dbs.dao.model.CallModelDao;
import com.itxinfei.callcenter.aster.dbs.dao.budget.mapper.RealtimeUsageMapper;
import com.itxinfei.callcenter.aster.dbs.dao.seat.CallSeatScheduleDao;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrRecordingContentVO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrRecordingVO;
import com.itxinfei.callcenter.aster.service.ICdrExportAuditService;
import com.itxinfei.callcenter.aster.service.support.FunctionCodes;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.resource.api.dto.FileDTO;
import com.itxinfei.callcenter.resource.api.feign.FileClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 批 80 录音取字节单测：钉住「归属校验在服务端」与「只代理对象存储录音」。
 *
 * <p>越权形态（§106.5 / §107.4）：文件表无租户列，按 id 直取字节不校验归属；
 * 这里锁死 recordingContent 必须先过 requireCall，且不再向前端泄露明文文件地址。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@ExtendWith(MockitoExtension.class)
class CdrRecordingContentTest {

    private static final long FILE_ID = 2138564111164223488L;

    @Mock
    private CdrDao cdrDao;
    @Mock
    private CallAgentDao callAgentDao;
    @Mock
    private CallModelDao callModelDao;
    @Mock
    private RealtimeUsageMapper realtimeUsageMapper;
    @Mock
    private CallSeatScheduleDao callSeatScheduleDao;
    @Mock
    private ICdrExportAuditService cdrExportAuditService;
    @Mock
    private FunctionCodes functionCodes;
    @Mock
    private FileClient fileClient;

    @InjectMocks
    private CallCdrServiceImpl service;

    /** 跨租户 / 不存在的通话：一句都取不到（V-SEC-FILE-01 的服务侧形态） */
    @Test
    void crossTenantCallCannotReadContent() {
        when(cdrDao.getCall(1L)).thenReturn(null);
        assertThrows(CallcenterException.class, () -> service.recordingContent(1L));
        verifyNoInteractions(fileClient);
    }

    /** Asterisk 本地路径不归文件服务代管，直接不代理 */
    @Test
    void localAsteriskPathIsNotProxied() {
        CallInfoDO call = new CallInfoDO();
        call.setFileId("C:\\recording\\20260707.wav");
        when(cdrDao.getCall(2L)).thenReturn(call);

        assertNull(service.recordingContent(2L));
        verifyNoInteractions(fileClient);
    }

    /** 文件服务返回空内容时不冒充有录音 */
    @Test
    void emptyFileBytesReturnsNull() {
        CallInfoDO call = new CallInfoDO();
        call.setFileId(String.valueOf(FILE_ID));
        when(cdrDao.getCall(3L)).thenReturn(call);
        FileDTO dto = new FileDTO();
        dto.setContent(new byte[0]);
        when(fileClient.getFileDetail(FILE_ID)).thenReturn(R.data(dto));

        assertNull(service.recordingContent(3L));
    }

    /** 正常取到字节时 MIME 按后缀推断，wav 必须是 audio/wav */
    @Test
    void wavBytesAreReturnedWithAudioMime() {
        CallInfoDO call = new CallInfoDO();
        call.setFileId(String.valueOf(FILE_ID));
        when(cdrDao.getCall(4L)).thenReturn(call);
        FileDTO dto = new FileDTO();
        dto.setName("recording_20260707220855.wav");
        dto.setFileType("wav");
        dto.setContent(new byte[]{1, 2, 3});
        when(fileClient.getFileDetail(FILE_ID)).thenReturn(R.data(dto));

        CdrRecordingContentVO vo = service.recordingContent(4L);

        assertNotNull(vo);
        assertEquals("audio/wav", vo.getContentType());
        assertEquals("recording_20260707220855.wav", vo.getName());
        assertArrayEquals(new byte[]{1, 2, 3}, vo.getData());
    }

    /**
     * O-1：MIME 推断与语音库端点共用 MediaContentType——fileType 缺失时按路径后缀兜底，
     * gsm 录音（hutool FileTypeUtil 识别不出）同样拿得到 audio/gsm。
     */
    @Test
    void mimeTypeFallsBackToPathAndRecognizesGsm() {
        CallInfoDO call = new CallInfoDO();
        call.setFileId(String.valueOf(FILE_ID));
        when(cdrDao.getCall(6L)).thenReturn(call);
        FileDTO dto = new FileDTO();
        dto.setName("recording_20260707.gsm");
        dto.setPath("/data/recording/recording_20260707.gsm");
        dto.setContent(new byte[]{5, 6});
        when(fileClient.getFileDetail(FILE_ID)).thenReturn(R.data(dto));

        CdrRecordingContentVO vo = service.recordingContent(6L);

        assertNotNull(vo);
        assertEquals("audio/gsm", vo.getContentType());
        assertArrayEquals(new byte[]{5, 6}, vo.getData());
    }

    /** 旧契约收紧：录音标识仍给 fileId，但不再拼明文文件服务地址 */
    @Test
    void recordingVoNoLongerCarriesPlaintextFileUrl() {
        CallInfoDO call = new CallInfoDO();
        call.setFileId(String.valueOf(FILE_ID));
        when(cdrDao.getCall(5L)).thenReturn(call);

        CdrRecordingVO vo = service.recording(5L);

        assertEquals(String.valueOf(FILE_ID), vo.getFileId());
        assertNull(vo.getUrl());
        verifyNoInteractions(fileClient);
    }
}
