package com.itxinfei.callcenter.aster.service.support;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 录音告知音口径（C3）：默认开、可关；没配音频文件就不播且不报错。
 *
 * @author itxinfei（心飞为你飞）
 */
class RecordNoticeResolverTest {

    private final TenantConfigReader configReader = mock(TenantConfigReader.class);
    private final VoicePathResolver voicePathResolver = mock(VoicePathResolver.class);
    private final RecordNoticeResolver resolver =
            new RecordNoticeResolver(configReader, voicePathResolver);

    @Test
    void noConfigMeansEnabledByDefaultButNoFileSoSilent() {
        when(configReader.read("000001")).thenReturn(Map.of());

        assertThat(resolver.resolveNoticeFile("000001")).isEmpty();
        // 没有配置项就不该去解析音频文件
        verify(voicePathResolver, never()).resolve(anyString());
    }

    @Test
    void enabledByDefaultAndResolvesVoiceIdToLandingPath() {
        when(configReader.read("000001")).thenReturn(Map.of("recordNoticeFileId", "7"));
        when(voicePathResolver.resolve("voice:7")).thenReturn("/data/voice/9988");

        assertThat(resolver.resolveNoticeFile("000001")).isEqualTo("/data/voice/9988");
        verify(voicePathResolver).resolve("voice:7");
    }

    @Test
    void explicitFalseDisablesEvenIfFileConfigured() {
        when(configReader.read("000001"))
                .thenReturn(Map.of("recordNoticeEnabled", "false", "recordNoticeFileId", "7"));

        assertThat(resolver.resolveNoticeFile("000001")).isEmpty();
        verify(voicePathResolver, never()).resolve(anyString());
    }

    @Test
    void zeroAndChineseNoAlsoCountAsDisabled() {
        when(configReader.read("000001")).thenReturn(Map.of("recordNoticeEnabled", "0", "recordNoticeFileId", "7"));
        assertThat(resolver.resolveNoticeFile("000001")).isEmpty();

        when(configReader.read("000002")).thenReturn(Map.of("recordNoticeEnabled", "否", "recordNoticeFileId", "7"));
        assertThat(resolver.resolveNoticeFile("000002")).isEmpty();
    }

    @Test
    void enabledWithoutFileIsSilentInsteadOfError() {
        when(configReader.read("000001")).thenReturn(Map.of("recordNoticeEnabled", "true"));

        assertThat(resolver.resolveNoticeFile("000001")).isEmpty();
        verify(voicePathResolver, never()).resolve(anyString());
    }

    @Test
    void resolverFailureFallsBackToSilent() {
        when(configReader.read("000001")).thenReturn(Map.of("recordNoticeFileId", "7"));
        when(voicePathResolver.resolve("voice:7")).thenThrow(new IllegalStateException("boom"));

        assertThat(resolver.resolveNoticeFile("000001")).isEmpty();
    }

    @Test
    void configReaderFailureFallsBackToSilent() {
        when(configReader.read("000001")).thenThrow(new IllegalStateException("redis down"));

        assertThat(resolver.resolveNoticeFile("000001")).isEmpty();
    }

    @Test
    void noticePurposeConstantMatchesEnum() {
        assertThat(RecordNoticeResolver.isNoticePurpose(4)).isTrue();
        assertThat(RecordNoticeResolver.isNoticePurpose(0)).isFalse();
    }
}
