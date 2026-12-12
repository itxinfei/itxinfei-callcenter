package com.itxinfei.callcenter.aster.realtime.archive;

import com.itxinfei.callcenter.aster.dbs.dao.realtime.CallRealtimeTurnDao;
import com.itxinfei.callcenter.aster.dbs.entity.realtime.CallRealtimeTurnDO;
import com.itxinfei.callcenter.aster.realtime.intercept.TurnContext;
import com.itxinfei.callcenter.aster.realtime.model.RealtimeSessionConfig;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.resource.api.feign.FileClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

import java.nio.ByteBuffer;

/**
 * 轮次留档字段口径：正常轮次、空轮次跳过、超长截断、缺关联仍记录。
 */
class RealtimeTurnRecorderTest {

    private CallRealtimeTurnDao turnDao;
    private FileClient fileClient;
    private RealtimeTurnRecorder recorder;
    private TurnContext context;

    @BeforeEach
    void setUp() {
        turnDao = mock(CallRealtimeTurnDao.class);
        fileClient = mock(FileClient.class);
        when(fileClient.uploadByte(any(), any())).thenReturn(R.data(999L));
        recorder = new RealtimeTurnRecorder(turnDao, fileClient);
        RealtimeSessionConfig config = new RealtimeSessionConfig().setAgentId(7L);
        context = new TurnContext(config, "PJSIP/1000-00000001");
        context.attr(RealtimeTurnRecorder.ATTR_LINKED_ID, "17600000000.123");
        context.beginTurn();
    }

    @Test
    void recordsNormalTurn() {
        context.setUserText("我想查一下物流");
        context.setBotText("好的，请提供运单号。");

        recorder.afterTurn(context);

        ArgumentCaptor<CallRealtimeTurnDO> captor = ArgumentCaptor.forClass(CallRealtimeTurnDO.class);
        verify(turnDao, timeout(2000)).save(captor.capture());
        CallRealtimeTurnDO saved = captor.getValue();
        assertEquals(7L, saved.getAgentId());
        assertEquals("17600000000.123", saved.getLinkedId());
        assertEquals("PJSIP/1000-00000001", saved.getChannelName());
        assertEquals(1, saved.getSeq());
        assertEquals("我想查一下物流", saved.getUserText());
        assertEquals("好的，请提供运单号。", saved.getBotText());
        assertFalse(saved.getInterrupted());
    }

    /** 生成指定采样数的定值 PCM（16bit 小端单声道） */
    private static byte[] pcm(int samples, short value) {
        byte[] pcm = new byte[samples * 2];
        for (int i = 0; i < samples; i++) {
            pcm[i * 2] = (byte) (value & 0xFF);
            pcm[i * 2 + 1] = (byte) ((value >> 8) & 0xFF);
        }
        return pcm;
    }

    @Test
    void marksInterruptedTurn() {
        context.setBotText("已生成但被截断的回复");
        context.setInterrupted(true);

        recorder.afterTurn(context);

        ArgumentCaptor<CallRealtimeTurnDO> captor = ArgumentCaptor.forClass(CallRealtimeTurnDO.class);
        verify(turnDao, timeout(2000)).save(captor.capture());
        assertTrue(captor.getValue().getInterrupted());
    }

    @Test
    void skipsTurnWithoutAnyText() {
        recorder.afterTurn(context);

        verify(turnDao, never()).save(any());
    }

    @Test
    void truncatesOversizedTextToColumnLimit() {
        context.setUserText("客".repeat(2500));
        context.setBotText("服".repeat(4500));

        recorder.afterTurn(context);

        ArgumentCaptor<CallRealtimeTurnDO> captor = ArgumentCaptor.forClass(CallRealtimeTurnDO.class);
        verify(turnDao, timeout(2000)).save(captor.capture());
        assertEquals(2000, captor.getValue().getUserText().length());
        assertEquals(4000, captor.getValue().getBotText().length());
    }

    @Test
    void uploadsCombinedTurnAudioAndWritesFileId() {
        context.setUserText("我想查一下物流");
        context.setBotText("好的，请提供运单号。");
        context.setUserAudio(pcm(1000, (short) 8000));
        // 模型音频 24k，留档器需重采样到 8k 再拼接
        context.setBotAudio(pcm(3000, (short) 9000));
        context.attr(RealtimeTurnRecorder.ATTR_BOT_SAMPLE_RATE, 24000);

        recorder.afterTurn(context);

        ArgumentCaptor<CallRealtimeTurnDO> captor = ArgumentCaptor.forClass(CallRealtimeTurnDO.class);
        verify(turnDao, timeout(2000)).save(captor.capture());
        assertEquals(999L, captor.getValue().getFileId());

        ArgumentCaptor<byte[]> wavCaptor = ArgumentCaptor.forClass(byte[].class);
        ArgumentCaptor<String> nameCaptor = ArgumentCaptor.forClass(String.class);
        verify(fileClient, timeout(2000)).uploadByte(wavCaptor.capture(), nameCaptor.capture());
        assertEquals("turn_17600000000_123_1.wav", nameCaptor.getValue());
        byte[] wav = wavCaptor.getValue();
        // WAV 头 44 字节 + 用户 2000 + 间隔 320 + 模型重采样后约 2000
        assertTrue(wav.length > 44 + 2000 + 320, "合成音频长度异常: " + wav.length);
        int rate = ByteBuffer.wrap(wav, 24, 4).order(java.nio.ByteOrder.LITTLE_ENDIAN).getInt();
        assertEquals(8000, rate);
    }

    @Test
    void skipsUploadWhenNoAudio() {
        context.setUserText("你好");

        recorder.afterTurn(context);

        verify(turnDao, timeout(2000)).save(any());
        verify(fileClient, never()).uploadByte(any(), any());
    }

    @Test
    void missingLinkedIdStillRecorded() {
        TurnContext bare = new TurnContext(new RealtimeSessionConfig().setAgentId(9L), "PJSIP/1000-00000002");
        bare.beginTurn();
        bare.setUserText("你好");

        recorder.afterTurn(bare);

        ArgumentCaptor<CallRealtimeTurnDO> captor = ArgumentCaptor.forClass(CallRealtimeTurnDO.class);
        verify(turnDao, timeout(2000)).save(captor.capture());
        assertNull(captor.getValue().getLinkedId());
        assertEquals(9L, captor.getValue().getAgentId());
    }
}
