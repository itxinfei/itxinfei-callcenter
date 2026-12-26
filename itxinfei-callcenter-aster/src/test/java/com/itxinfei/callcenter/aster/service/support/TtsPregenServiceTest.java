package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.constants.VoicePurposeEnum;
import com.itxinfei.callcenter.aster.dbs.entity.media.CallVoiceFileDO;
import com.itxinfei.callcenter.aster.internal.audio.WavUtil;
import com.itxinfei.callcenter.aster.pojo.vo.tts.TtsPregenVO;
import com.itxinfei.callcenter.aster.service.ICallVoiceFileService;
import com.itxinfei.callcenter.aster.tripartite.property.DashScopeProperty;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterException;
import com.itxinfei.callcenter.platform.rsp.R;
import com.itxinfei.callcenter.resource.api.feign.FileClient;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * TTS 预生成：封装 wav、入库字段、缺省参数口径、批量容错与入参校验。
 * 网络合成由假引擎替代；真实厂商参数组合已在真机冒烟中验证（cosyvoice-v3-flash + longanyang）。
 */
class TtsPregenServiceTest {

    private static final int ONE_SECOND_PCM = 16000;

    private final DashScopeProperty dashScopeProperty = mock(DashScopeProperty.class);
    private final FileClient fileClient = mock(FileClient.class);
    private final ICallVoiceFileService callVoiceFileService = mock(ICallVoiceFileService.class);

    @Test
    void pregenerateWrapsWavAndPersists() {
        when(fileClient.uploadByte(any(byte[].class), anyString())).thenReturn(R.ok("ok", 42L));
        when(callVoiceFileService.create(any(CallVoiceFileDO.class))).thenReturn(true);
        TtsPregenService service = new TtsPregenService(dashScopeProperty, fileClient,
                callVoiceFileService, (text, model, voice, sampleRate) -> new byte[ONE_SECOND_PCM]);

        TtsPregenVO vo = new TtsPregenVO();
        vo.setText("您好，欢迎致电心飞呼叫");
        vo.setName("欢迎词");
        CallVoiceFileDO saved = service.pregenerate(vo, 7L);

        assertThat(saved.getName()).isEqualTo("欢迎词");
        assertThat(saved.getFileId()).isEqualTo(42L);
        assertThat(saved.getFormat()).isEqualTo("wav");
        // 8000Hz × 16bit 单声道 → 16000 字节正好 1 秒
        assertThat(saved.getDuration()).isEqualTo(1000);
        assertThat(saved.getPurpose()).isEqualTo(VoicePurposeEnum.GENERAL);
        assertThat(saved.getEnabled()).isTrue();

        ArgumentCaptor<byte[]> wavCaptor = ArgumentCaptor.forClass(byte[].class);
        verify(fileClient).uploadByte(wavCaptor.capture(), anyString());
        byte[] wav = wavCaptor.getValue();
        assertThat(wav.length).isEqualTo(44 + ONE_SECOND_PCM);
        assertThat(new String(wav, 0, 4, StandardCharsets.US_ASCII)).isEqualTo("RIFF");
        assertThat(new String(wav, 8, 4, StandardCharsets.US_ASCII)).isEqualTo("WAVE");
        assertThat(new String(wav, 36, 4, StandardCharsets.US_ASCII)).isEqualTo("data");
    }

    @Test
    void rejectsOverLongTextWithoutCallingVendor() {
        TtsPregenService service = newService((t, m, v, s) -> new byte[0]);
        TtsPregenVO vo = new TtsPregenVO();
        vo.setText("x".repeat(501));

        // D-T12-02：入参校验口径由 IllegalStateException(500) 改为 CallcenterException(Business=300)
        assertThatThrownBy(() -> service.pregenerate(vo, null))
                .isInstanceOfSatisfying(CallcenterException.class, e -> {
                    assertThat(e.getCode()).isEqualTo(CallcenterError.Business.getCode());
                    assertThat(e).hasMessageContaining("最长 500");
                });
        verifyNoInteractions(fileClient, callVoiceFileService);
    }

    @Test
    void rejectsBlankText() {
        TtsPregenService service = newService((t, m, v, s) -> new byte[0]);
        TtsPregenVO vo = new TtsPregenVO();
        vo.setText("  ");

        assertThatThrownBy(() -> service.pregenerate(vo, null))
                .isInstanceOfSatisfying(CallcenterException.class, e -> {
                    assertThat(e.getCode()).isEqualTo(CallcenterError.Business.getCode());
                    assertThat(e).hasMessageContaining("文本不能为空");
                });
    }

    @Test
    void rejectsUnsupportedSampleRate() {
        TtsPregenService service = newService((t, m, v, s) -> new byte[0]);
        TtsPregenVO vo = new TtsPregenVO();
        vo.setText("你好");
        vo.setSampleRate(9600);

        assertThatThrownBy(() -> service.pregenerate(vo, null))
                .isInstanceOfSatisfying(CallcenterException.class, e -> {
                    assertThat(e.getCode()).isEqualTo(CallcenterError.Business.getCode());
                    assertThat(e).hasMessageContaining("采样率仅支持");
                });
    }

    @Test
    void appliesDefaultsAndPurpose() {
        when(fileClient.uploadByte(any(byte[].class), anyString())).thenReturn(R.ok("ok", 1L));
        when(callVoiceFileService.create(any(CallVoiceFileDO.class))).thenReturn(true);
        String[] seen = new String[3];
        TtsPregenService service = new TtsPregenService(dashScopeProperty, fileClient,
                callVoiceFileService, (text, model, voice, sampleRate) -> {
                    seen[0] = model;
                    seen[1] = voice;
                    seen[2] = String.valueOf(sampleRate);
                    return new byte[ONE_SECOND_PCM];
                });

        TtsPregenVO vo = new TtsPregenVO();
        vo.setText("您好");
        vo.setPurpose(3);
        service.pregenerate(vo, null);

        assertThat(seen[0]).isEqualTo("cosyvoice-v3-flash");
        assertThat(seen[1]).isEqualTo("longanyang");
        assertThat(seen[2]).isEqualTo("8000");

        ArgumentCaptor<CallVoiceFileDO> captor = ArgumentCaptor.forClass(CallVoiceFileDO.class);
        verify(callVoiceFileService).create(captor.capture());
        assertThat(captor.getValue().getPurpose()).isEqualTo(VoicePurposeEnum.IVR);
    }

    @Test
    void wavHeaderLayout() {
        byte[] wav = WavUtil.pcmToWav(new byte[ONE_SECOND_PCM], 8000);
        assertThat(wav.length).isEqualTo(44 + ONE_SECOND_PCM);
        assertThat(new String(wav, 0, 4, StandardCharsets.US_ASCII)).isEqualTo("RIFF");
        assertThat(new String(wav, 8, 4, StandardCharsets.US_ASCII)).isEqualTo("WAVE");
        assertThat(new String(wav, 12, 4, StandardCharsets.US_ASCII)).isEqualTo("fmt ");
        assertThat(WavUtil.durationMs(ONE_SECOND_PCM, 8000)).isEqualTo(1000);
        assertThat(WavUtil.durationMs(ONE_SECOND_PCM, 16000)).isEqualTo(500);
    }

    /** 批量条目未命名时必须带批次序号，否则同秒生成的名字相同、第二条起撞语音库唯一校验 */
    @Test
    void autoNameCarriesBatchIndexToAvoidDuplicate() {
        when(fileClient.uploadByte(any(byte[].class), anyString())).thenReturn(R.ok("ok", 43L));
        when(callVoiceFileService.create(any(CallVoiceFileDO.class))).thenReturn(true);
        TtsPregenService service = newService((text, model, voice, sampleRate) -> new byte[ONE_SECOND_PCM]);

        TtsPregenVO first = new TtsPregenVO();
        first.setText("第一条");
        CallVoiceFileDO firstSaved = service.pregenerate(first, 7L, 0);

        TtsPregenVO second = new TtsPregenVO();
        second.setText("第二条");
        CallVoiceFileDO secondSaved = service.pregenerate(second, 7L, 1);

        assertThat(firstSaved.getName()).startsWith("TTS合成-").doesNotEndWith("-1");
        assertThat(secondSaved.getName()).startsWith("TTS合成-").endsWith("-1");
        assertThat(firstSaved.getName()).isNotEqualTo(secondSaved.getName());
    }

    /** 显式命名不受批次序号影响，避免同名场景被画蛇添足 */
    @Test
    void explicitNameIgnoresBatchIndex() {
        when(fileClient.uploadByte(any(byte[].class), anyString())).thenReturn(R.ok("ok", 44L));
        when(callVoiceFileService.create(any(CallVoiceFileDO.class))).thenReturn(true);
        TtsPregenService service = newService((text, model, voice, sampleRate) -> new byte[ONE_SECOND_PCM]);

        TtsPregenVO vo = new TtsPregenVO();
        vo.setText("欢迎词");
        vo.setName("  欢迎词  ");
        CallVoiceFileDO saved = service.pregenerate(vo, 7L, 5);

        assertThat(saved.getName()).isEqualTo("欢迎词");
    }

    private TtsPregenService newService(TtsPregenService.PcmTtsEngine engine) {
        return new TtsPregenService(dashScopeProperty, fileClient, callVoiceFileService, engine);
    }
}
