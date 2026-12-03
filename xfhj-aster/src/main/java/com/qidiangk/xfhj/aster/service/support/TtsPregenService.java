package com.qidiangk.xfhj.aster.service.support;

import cn.hutool.core.date.DateUtil;
import com.alibaba.dashscope.audio.tts.SpeechSynthesisAudioFormat;
import com.alibaba.dashscope.audio.tts.SpeechSynthesisParam;
import com.alibaba.dashscope.audio.tts.SpeechSynthesizer;
import com.qidiangk.xfhj.aster.constants.VoicePurposeEnum;
import com.qidiangk.xfhj.aster.dbs.entity.media.CallVoiceFileDO;
import com.qidiangk.xfhj.aster.internal.audio.WavUtil;
import com.qidiangk.xfhj.aster.pojo.vo.tts.TtsPregenResultVO;
import com.qidiangk.xfhj.aster.pojo.vo.tts.TtsPregenVO;
import com.qidiangk.xfhj.aster.service.ICallVoiceFileService;
import com.qidiangk.xfhj.aster.tripartite.property.DashScopeProperty;
import com.qidiangk.xfhj.platform.rsp.R;
import com.qidiangk.xfhj.platform.util.Fc;
import com.qidiangk.xfhj.resource.api.feign.FileClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * TTS 预生成：把文本提前合成成语音文件入语音库，之后 IVR 放音/排队音等场景直接引用文件，
 * 不必在通话现场等实时合成，首段语音更快播出。
 *
 * <p>为什么单独走离线合成而不用现有 {@code TtsClient}：那套客户端是给实时会话设计的流式接口
 * （边合成边往播放管道写、内部还有 5 秒完成等待），用来落盘长音频会被截断；离线接口一次调用拿全量 PCM，
 * 更适合"提前生成、长期复用"的场景。</p>
 *
 * <p>产物落在 {@code call_voice_file}，与手动上传的录音同库管理：文件名重名校验、启用开关、
 * 下发清单（{@code /voice/dispatch}）都自动生效，运营在流程节点填 {@code voice:<id>} 即可引用。</p>
 *
 * @author 心飞
 */
@Slf4j
@Service
public class TtsPregenService {

    /** 单次合成的文本上限：再长就该拆句或走录音，离线接口也会明显变慢 */
    private static final int MAX_TEXT_LENGTH = 500;

    /** 批量一次最多合成条数，避免一个请求长时间占住 HTTP 线程 */
    private static final int MAX_BATCH_SIZE = 20;

    private static final String DEFAULT_MODEL = "cosyvoice-v2";
    private static final String DEFAULT_VOICE = "longxiaochun";
    private static final int DEFAULT_SAMPLE_RATE = 8000;

    private final DashScopeProperty dashScopeProperty;
    private final FileClient fileClient;
    private final ICallVoiceFileService callVoiceFileService;
    private final PcmTtsEngine pcmTtsEngine;

    public TtsPregenService(DashScopeProperty dashScopeProperty, FileClient fileClient,
                            ICallVoiceFileService callVoiceFileService) {
        this(dashScopeProperty, fileClient, callVoiceFileService,
                new DashScopeOfflinePcmEngine(dashScopeProperty));
    }

    /**
     * 带自定义引擎的构造器：生产走默认 DashScope 离线引擎，单测可注入假引擎绕开网络。
     */
    public TtsPregenService(DashScopeProperty dashScopeProperty, FileClient fileClient,
                            ICallVoiceFileService callVoiceFileService, PcmTtsEngine pcmTtsEngine) {
        this.dashScopeProperty = dashScopeProperty;
        this.fileClient = fileClient;
        this.callVoiceFileService = callVoiceFileService;
        this.pcmTtsEngine = pcmTtsEngine;
    }

    /**
     * 预生成一条语音文件。
     *
     * @param vo       合成参数
     * @param operator 操作人（可空，语音库由平台侧补创建人）
     * @return 入库后的语音文件
     */
    public CallVoiceFileDO pregenerate(TtsPregenVO vo, Long operator) {
        String text = requireText(vo.getText());
        int sampleRate = normalizeSampleRate(vo.getSampleRate());
        VoicePurposeEnum purpose = normalizePurpose(vo.getPurpose());

        byte[] pcm;
        try {
            pcm = pcmTtsEngine.synthesize(text, normalizeModel(vo.getModel()),
                    normalizeVoice(vo.getVoice()), sampleRate);
        } catch (Exception exception) {
            throw new IllegalStateException("TTS 合成失败：" + exception.getMessage(), exception);
        }
        if (pcm == null || pcm.length == 0) {
            throw new IllegalStateException("TTS 合成结果为空");
        }
        byte[] wav = WavUtil.pcmToWav(pcm, sampleRate);

        String name = resolveName(vo.getName(), 0);
        Long fileId = upload(name, wav);

        CallVoiceFileDO voiceFile = new CallVoiceFileDO();
        voiceFile.setName(name);
        voiceFile.setFileId(fileId);
        voiceFile.setFormat("wav");
        voiceFile.setDuration(WavUtil.durationMs(pcm.length, sampleRate));
        voiceFile.setPurpose(purpose);
        voiceFile.setEnabled(Boolean.TRUE);
        callVoiceFileService.create(voiceFile);
        log.info("[TTS预生成] 合成并入库成功：name={}, fileId={}, duration={}ms, operator={}",
                name, fileId, voiceFile.getDuration(), operator);
        return voiceFile;
    }

    /**
     * 批量预生成：逐条合成，单条失败不影响其它条目，结果按入参顺序返回。
     */
    public List<TtsPregenResultVO> pregenerateBatch(List<TtsPregenVO> items, Long operator) {
        if (items == null || items.isEmpty()) {
            return List.of();
        }
        if (items.size() > MAX_BATCH_SIZE) {
            throw new IllegalStateException("一次最多批量合成 " + MAX_BATCH_SIZE + " 条");
        }
        long stamp = System.currentTimeMillis();
        List<TtsPregenResultVO> results = new ArrayList<>(items.size());
        for (int i = 0; i < items.size(); i++) {
            TtsPregenVO item = items.get(i);
            String text = item == null ? null : item.getText();
            if (Fc.isBlank(text)) {
                results.add(TtsPregenResultVO.fail(text, null, "合成文本不能为空"));
                continue;
            }
            try {
                CallVoiceFileDO voiceFile = pregenerate(item, operator);
                results.add(TtsPregenResultVO.ok(text.trim(), voiceFile.getName(), voiceFile.getId()));
            } catch (Exception exception) {
                String name = item.getName() == null ? null : item.getName().trim();
                log.warn("[TTS预生成] 第 {} 条合成失败：text={}, error={}", i + 1, text, exception.getMessage());
                results.add(TtsPregenResultVO.fail(text.trim(), name, exception.getMessage()));
            }
        }
        log.info("[TTS预生成] 批量完成：共 {} 条，耗时 {}ms", items.size(), System.currentTimeMillis() - stamp);
        return results;
    }

    private Long upload(String name, byte[] wav) {
        R<Long> result;
        try {
            result = fileClient.uploadByte(wav, name + ".wav");
        } catch (Exception exception) {
            throw new IllegalStateException("上传合成音频失败：" + exception.getMessage(), exception);
        }
        if (result == null || !result.isStatus() || result.getData() == null) {
            String message = result == null ? "无响应" : result.getMessage();
            throw new IllegalStateException("上传合成音频失败：" + message);
        }
        return result.getData();
    }

    private String resolveName(String raw, int index) {
        if (Fc.isNotBlank(raw)) {
            return raw.trim();
        }
        // 批量重名会被语音库的唯一性校验拦下，自动名带上序号与毫秒时间戳
        String suffix = index > 0 ? "-" + index : "";
        return "TTS合成-" + DateUtil.format(new Date(), "yyyyMMddHHmmss") + suffix;
    }

    private String requireText(String text) {
        if (Fc.isBlank(text)) {
            throw new IllegalStateException("合成文本不能为空");
        }
        String trimmed = text.trim();
        if (trimmed.length() > MAX_TEXT_LENGTH) {
            throw new IllegalStateException("合成文本最长 " + MAX_TEXT_LENGTH + " 字");
        }
        return trimmed;
    }

    private VoicePurposeEnum normalizePurpose(Integer purpose) {
        if (purpose == null) {
            return VoicePurposeEnum.GENERAL;
        }
        if (purpose < 0 || purpose > 3) {
            throw new IllegalStateException("语音用途只能是 0-3");
        }
        return VoicePurposeEnum.of(purpose);
    }

    private String normalizeModel(String model) {
        return Fc.isBlank(model) ? DEFAULT_MODEL : model.trim();
    }

    private String normalizeVoice(String voice) {
        return Fc.isBlank(voice) ? DEFAULT_VOICE : voice.trim();
    }

    private int normalizeSampleRate(Integer sampleRate) {
        if (sampleRate == null) {
            return DEFAULT_SAMPLE_RATE;
        }
        if (sampleRate <= 0) {
            throw new IllegalStateException("采样率必须大于 0");
        }
        return sampleRate;
    }

    /**
     * 离线合成引擎：只负责拿到整段 PCM，不关心封装与入库。
     * 抽出来是为了让预生成链路可以脱离厂商网络做验证。
     */
    @FunctionalInterface
    public interface PcmTtsEngine {

        byte[] synthesize(String text, String model, String voice, int sampleRate) throws Exception;
    }

    /**
     * DashScope 离线合成：一次 HTTP 调用拿全量 PCM，输出格式固定 PCM（16bit 单声道），
     * 采样率由调用方指定。模型名必须是离线模型（如 cosyvoice-v2），不能填实时会话那批模型名。
     */
    private static final class DashScopeOfflinePcmEngine implements PcmTtsEngine {

        private final DashScopeProperty dashScopeProperty;

        private DashScopeOfflinePcmEngine(DashScopeProperty dashScopeProperty) {
            this.dashScopeProperty = dashScopeProperty;
        }

        @Override
        public byte[] synthesize(String text, String model, String voice, int sampleRate) {
            if (Fc.isBlank(dashScopeProperty.getApiKey())) {
                throw new IllegalStateException("未配置 DashScope apiKey，无法合成");
            }
            SpeechSynthesisParam param = SpeechSynthesisParam.builder()
                    .apiKey(dashScopeProperty.getApiKey())
                    .model(model)
                    // 离线接口没有独立的 voice 字段，音色走 parameters（请求体里的 "voice"）
                    .parameter("voice", voice)
                    .format(SpeechSynthesisAudioFormat.PCM)
                    .sampleRate(sampleRate)
                    .text(text)
                    .build();
            ByteBuffer buffer = new SpeechSynthesizer().call(param);
            if (buffer == null || !buffer.hasRemaining()) {
                throw new IllegalStateException("DashScope 返回空音频");
            }
            byte[] pcm = new byte[buffer.remaining()];
            buffer.get(pcm);
            return pcm;
        }
    }
}
