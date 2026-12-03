package com.qidiangk.xfhj.aster.service.support;

import com.qidiangk.xfhj.aster.constants.VoicePurposeEnum;
import com.qidiangk.xfhj.aster.dbs.entity.media.CallVoiceFileDO;
import com.qidiangk.xfhj.aster.internal.audio.WavUtil;
import com.qidiangk.xfhj.aster.pojo.vo.tts.TtsPregenResultVO;
import com.qidiangk.xfhj.aster.pojo.vo.tts.TtsPregenVO;
import com.qidiangk.xfhj.aster.service.ICallVoiceFileService;
import com.qidiangk.xfhj.aster.tripartite.property.DashScopeProperty;
import com.qidiangk.xfhj.platform.rsp.R;
import com.qidiangk.xfhj.resource.api.feign.FileClient;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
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
        vo.setText("您好，欢迎致电心飞呼叫中心");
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

        assertThatThrownBy(() -> service.pregenerate(vo, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("最长 500");
        verifyNoInteractions(fileClient, callVoiceFileService);
    }

    @Test
    void rejectsBlankText() {
        TtsPregenService service = newService((t, m, v, s) -> new byte[0]);
        TtsPregenVO vo = new TtsPregenVO();
        vo.setText("  ");

        assertThatThrownBy(() -> service.pregenerate(vo, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("文本不能为空");
    }

    @Test
    void rejectsUnsupportedSampleRate() {
        TtsPregenService service = newService((t, m, v, s) -> new byte[0]);
        TtsPregenVO vo = new TtsPregenVO();
        vo.setText("你好");
        vo.setSampleRate(9600);

        assertThatThrownBy(() -> service.pregenerate(vo, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("采样率仅支持");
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
    void batchContinuesOnSingleFailure() {
        when(fileClient.uploadByte(any(byte[].class), anyString())).thenReturn(R.ok("ok", 1L));
        when(callVoiceFileService.create(any(CallVoiceFileDO.class))).thenReturn(true);
        TtsPregenService service = new TtsPregenService(dashScopeProperty, fileClient,
                callVoiceFileService, (text, model, voice, sampleRate) -> {
                    if (text.contains("坏")) {
                        throw new IllegalStateException("boom");
                    }
                    return new byte[ONE_SECOND_PCM];
                });

        List<TtsPregenVO> items = new ArrayList<>();
        items.add(vo("好的文本"));
        items.add(vo("坏文本"));
        List<TtsPregenResultVO> results = service.pregenerateBatch(items, null);

        assertThat(results).hasSize(2);
        assertThat(results.get(0).isSuccess()).isTrue();
        assertThat(results.get(1).isSuccess()).isFalse();
        assertThat(results.get(1).getErrorMessage()).contains("boom");
        verify(callVoiceFileService, times(1)).create(any(CallVoiceFileDO.class));
    }

    @Test
    void batchRejectsTooManyItems() {
        TtsPregenService service = newService((t, m, v, s) -> new byte[0]);
        List<TtsPregenVO> items = new ArrayList<>();
        for (int i = 0; i < 21; i++) {
            items.add(vo("文本" + i));
        }

        assertThatThrownBy(() -> service.pregenerateBatch(items, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("最多批量合成");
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

    private TtsPregenService newService(TtsPregenService.PcmTtsEngine engine) {
        return new TtsPregenService(dashScopeProperty, fileClient, callVoiceFileService, engine);
    }

    private static TtsPregenVO vo(String text) {
        TtsPregenVO vo = new TtsPregenVO();
        vo.setText(text);
        return vo;
    }
}
