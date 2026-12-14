package com.itxinfei.callcenter.platform.util;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link FileUtil#download} 下载长度口径回归测试。
 *
 * <p>锁定 D-T11-03 的修复行为：音/视频下载的 Content-Length 必须等于真实长度，
 * 不得再出现「真实长度 - 1」的截断写法（S3/MinIO 流式场景下会按缓冲块大小截断）。</p>
 */
class FileUtilDownloadTest {

    private static final int MEDIA_LEN = 44;

    /** 记录 download 过程中写下的响应头 */
    private static class Recorder {
        final List<String> contentLengths = new ArrayList<>();
        final List<String> contentRanges = new ArrayList<>();
    }

    private HttpServletResponse mockResponse(Recorder recorder) throws IOException {
        HttpServletResponse response = mock(HttpServletResponse.class);
        ServletOutputStream out = new ServletOutputStream() {
            @Override
            public boolean isReady() {
                return true;
            }

            @Override
            public void setWriteListener(WriteListener writeListener) {
                // no-op
            }

            @Override
            public void write(int b) {
                // no-op：只验证头部与写出动作
            }
        };
        when(response.getOutputStream()).thenReturn(out);
        doAnswer(i -> {
            recorder.contentLengths.add((String) i.getArgument(1));
            return null;
        }).when(response).setHeader(eq("Content-Length"), anyString());
        doAnswer(i -> {
            recorder.contentRanges.add((String) i.getArgument(1));
            return null;
        }).when(response).setHeader(eq("Content-Range"), anyString());
        return response;
    }

    @Test
    void byteVersionUsesRealLengthForAudio() throws Exception {
        Recorder recorder = new Recorder();
        HttpServletResponse response = mockResponse(recorder);

        assertTrue(FileUtil.download(new byte[MEDIA_LEN], response, "play.mp3"));
        assertEquals(List.of(String.valueOf(MEDIA_LEN)), recorder.contentLengths, "Content-Length 必须等于真实长度");
        assertTrue(recorder.contentRanges.isEmpty(), "不应再写非法的 Content-Range");
    }

    @Test
    void fileVersionUsesRealLengthForVideo(@TempDir Path tempDir) throws Exception {
        Recorder recorder = new Recorder();
        HttpServletResponse response = mockResponse(recorder);
        File file = tempDir.resolve("clip.mp4").toFile();
        Files.write(file.toPath(), new byte[MEDIA_LEN]);

        assertTrue(FileUtil.download(file, response, "clip.mp4"));
        assertEquals(List.of(String.valueOf(MEDIA_LEN)), recorder.contentLengths);
        assertTrue(recorder.contentRanges.isEmpty());
    }

    @Test
    void streamVersionUsesGivenContentLength() throws Exception {
        Recorder recorder = new Recorder();
        HttpServletResponse response = mockResponse(recorder);

        assertTrue(FileUtil.download(new ByteArrayInputStream(new byte[MEDIA_LEN]), MEDIA_LEN, response, "record.wav"));
        assertEquals(List.of(String.valueOf(MEDIA_LEN)), recorder.contentLengths);
        assertTrue(recorder.contentRanges.isEmpty());
    }

    @Test
    void streamVersionWithoutLengthLeavesHeaderUnset() throws Exception {
        Recorder recorder = new Recorder();
        HttpServletResponse response = mockResponse(recorder);

        assertTrue(FileUtil.download(new ByteArrayInputStream(new byte[MEDIA_LEN]), -1L, response, "record.wav"));
        assertTrue(recorder.contentLengths.isEmpty(), "未知长度时不应预设 Content-Length");
        assertTrue(recorder.contentRanges.isEmpty());
    }

    @Test
    void legacyFourArgStreamOverloadKeepsNoWrongLength() throws Exception {
        // 兼容旧签名：未传长度时走未知长度分支，至少不再写出错误的 Content-Length
        Recorder recorder = new Recorder();
        HttpServletResponse response = mockResponse(recorder);

        assertTrue(FileUtil.download(new ByteArrayInputStream(new byte[MEDIA_LEN]), response, "record.wav"));
        assertTrue(recorder.contentLengths.isEmpty());
    }

    @Test
    void nonMediaDownloadSetsNoLength() throws Exception {
        Recorder recorder = new Recorder();
        HttpServletResponse response = mockResponse(recorder);

        assertTrue(FileUtil.download("hello".getBytes(java.nio.charset.StandardCharsets.UTF_8), response, "note.txt"));
        assertTrue(recorder.contentLengths.isEmpty(), "非音视频不预设长度");
        verify(response, never()).setHeader(eq("Content-Range"), anyString());
    }
}
