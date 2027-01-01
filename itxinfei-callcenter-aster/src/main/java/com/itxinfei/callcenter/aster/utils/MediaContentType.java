package com.itxinfei.callcenter.aster.utils;

import com.itxinfei.callcenter.platform.util.Fc;

import java.util.Locale;

/**
 * 音频 Content-Type 推断：语音库试听与通话录音回放两条受控取字节链路共用这一张表。
 *
 * <p>背景（O-1）：批 80/81 收口越权时，{@code /cdr/{id}/recording/content} 与
 * {@code /voice/{id}/content} 各自实现了一份 MIME 推断——CDR 侧认 fileType 再回退 path，
 * 语音侧只看 fileType。同一份录音从两个入口出去可能拿到不同 Content-Type，
 * gsm 这类 hutool {@code FileTypeUtil} 识别不出的格式在语音侧直接回落 octet-stream。
 * 这里收成唯一口径，两端都走 {@link #of(String, String)}。</p>
 *
 * <p>已知映射：wav / mp3(mpeg) / ogg(oga) / m4a / gsm；其余（含 Asterisk 的 sln 系列裸 PCM）
 * 保持 application/octet-stream——没有公认 MIME 就不猜，交播放器按字节处理。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
public final class MediaContentType {

    public static final String OCTET_STREAM = "application/octet-stream";

    private MediaContentType() {
    }

    /**
     * 按「文件类型字段 → 路径后缀」推断 MIME。
     *
     * @param fileType 文件服务入库的类型字段（hutool FileTypeUtil 给出的是扩展名，如 wav/mp3）
     * @param path     文件路径/名称，fileType 为空时按它兜底（如 recording_xxx.gsm）
     * @return 命中已知音频格式返回对应 MIME，否则 application/octet-stream
     */
    public static String of(String fileType, String path) {
        String source = Fc.isBlank(fileType) ? (path == null ? "" : path.trim()) : fileType.trim();
        if (source.isEmpty()) {
            return OCTET_STREAM;
        }
        String lower = source.toLowerCase(Locale.ROOT);
        // fileType 个别存储实现会落成 MIME（audio/mpeg），先削成最后一段再取后缀
        int slash = lower.lastIndexOf('/');
        if (slash >= 0) {
            lower = lower.substring(slash + 1);
        }
        int dot = lower.lastIndexOf('.');
        String ext = dot >= 0 ? lower.substring(dot + 1) : lower;
        return switch (ext) {
            case "wav" -> "audio/wav";
            case "mp3", "mpeg" -> "audio/mpeg";
            case "ogg", "oga" -> "audio/ogg";
            case "m4a" -> "audio/mp4";
            case "gsm" -> "audio/gsm";
            default -> OCTET_STREAM;
        };
    }
}
