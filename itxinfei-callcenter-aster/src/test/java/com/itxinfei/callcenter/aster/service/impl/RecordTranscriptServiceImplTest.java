package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.constants.CallMessageTypeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDetailDao;
import com.itxinfei.callcenter.aster.dbs.dao.realtime.CallRecordTranscriptDao;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.realtime.CallRecordTranscriptDO;
import com.itxinfei.callcenter.aster.tripartite.property.DashScopeProperty;
import com.itxinfei.callcenter.resource.api.feign.FileClient;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.aster.service.ICallQualityService;
import com.itxinfei.callcenter.aster.service.support.CallEventPublisher;
import com.itxinfei.callcenter.aster.service.support.VoicemailTicketService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 录音转写服务单测：锁定「已有 AI 实时文本才跳过转写」的口径。
 * <p>只凭 TRANSFER（转接通知）跳过会让转人工后的坐席段文本丢失，这里防回归。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@ExtendWith(MockitoExtension.class)
class RecordTranscriptServiceImplTest {

    @Mock
    private CallRecordTranscriptDao transcriptDao;
    @Mock
    private CallInfoDao callInfoDao;
    @Mock
    private CallInfoDetailDao callInfoDetailDao;
    @Mock
    private FileClient fileClient;
    @Mock
    private ICallQualityService callQualityService;
    @Mock
    private VoicemailTicketService voicemailTicketService;
    @Mock
    private CallEventPublisher callEventPublisher;
    /** transcribe 第一步就会读 ASR api-key；不注入会让两个用例都 NPE（7b8a7b71 引入的强依赖） */
    @Mock
    private DashScopeProperty dashScopeProperty;

    @InjectMocks
    private RecordTranscriptServiceImpl service;

    @Test
    void transferOnlyStillGoesToAsrInsteadOfSkipping() {
        // 该通话只有 TRANSFER 明细（AI 已转人工）：existsAiText=false，必须继续转写
        when(callInfoDao.getById(5L)).thenReturn(call("000000"));
        when(callInfoDetailDao.existsAiText(5L)).thenReturn(false);
        when(transcriptDao.getOneByField(any(), any())).thenReturn(null);
        // 没配 ASR key 时 transcribe 会直接跳过，测的就不是「继续转写」了
        when(dashScopeProperty.getApiKey()).thenReturn("test-key");
        // 没有可用音频：走失败落库，说明确实进了转写流程而不是提前 return
        when(fileClient.getFileDetail(9L)).thenReturn(R.ok());

        service.trigger(5L, 9L);

        verify(callInfoDetailDao).existsAiText(5L);
        verify(transcriptDao).save(argThat(row ->
                row.getStatus() != null && row.getStatus() == 2));
        verify(fileClient).getFileDetail(9L);
    }

    @Test
    void aiTextPresentSkipsTranscribeEntirely() {
        // 该通话已有用户/客服实时文本：不再花 ASR 的钱，且不碰文件服务
        when(callInfoDao.getById(6L)).thenReturn(call("000000"));
        when(callInfoDetailDao.existsAiText(6L)).thenReturn(true);
        // key 必须非空，否则会先被「未配置跳过」拦下，测不到 AI 文本跳过这一层
        when(dashScopeProperty.getApiKey()).thenReturn("test-key");

        service.trigger(6L, 8L);

        verify(callInfoDetailDao).existsAiText(6L);
        verify(transcriptDao, never()).save(any());
        verify(fileClient, never()).getFileDetail(anyLong());
        verify(callEventPublisher, never()).publish(any(), any(), any());
    }

    /** 消息类型字典值与转写跳过判定的锚点：USER/KF 是文本，TRANSFER 不是 */
    @Test
    void messageTypeDictionaryValuesUnchanged() {
        assertEquals(0, CallMessageTypeEnum.USER.toValue());
        assertEquals(1, CallMessageTypeEnum.KF.toValue());
        assertEquals(2, CallMessageTypeEnum.TRANSFER.toValue());
    }

    private CallInfoDO call(String tenantCode) {
        CallInfoDO call = new CallInfoDO();
        call.setId(5L);
        call.setTenantCode(tenantCode);
        return call;
    }
}
