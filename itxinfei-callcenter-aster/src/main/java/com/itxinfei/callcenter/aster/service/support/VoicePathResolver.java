package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.dbs.dao.media.CallVoiceFileDao;
import com.itxinfei.callcenter.aster.dbs.entity.media.CallVoiceFileDO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.itxinfei.callcenter.platform.util.Fc;

/**
 * 放音值解析：把"语音库 ID"换成 Asterisk 能播的本地路径。
 *
 * <p>流程节点里填的一直是路径字符串，实际运营根本记不住 {@code /data/voice/<雪花ID>}，
 * 所以这里允许直接填语音库里的 ID（或 {@code voice:<id>}），运行时再换成
 * {@code /data/voice/<fileId>}。文件由 {@code sync-voice.sh} 按 {@code /voice/dispatch} 清单拉下来。</p>
 *
 * <p>纯路径原样返回，不猜——老流程里写死的 {@code /data/voice/survey5} 不能因为升级就变成别的东西。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VoicePathResolver {

    private static final String DIR = "/data/voice/";
    private static final String PREFIX = "voice:";

    private final CallVoiceFileDao voiceFileDao;

    /**
     * 解析放音值。数字或 {@code voice:<数字>} 且语音库里确实存在这条记录时，返回本地路径；
     * 其它一切（含空值、已经是路径、纯文本）原样返回。
     */
    public String resolve(String value) {
        if (Fc.isBlank(value)) {
            return value;
        }
        String raw = value.trim();
        Long voiceId = parseVoiceId(raw);
        if (voiceId == null) {
            return value;
        }
        try {
            CallVoiceFileDO voice = voiceFileDao.getById(voiceId);
            if (voice == null || Fc.isNull(voice.getFileId())) {
                return value;
            }
            return DIR + voice.getFileId();
        } catch (Exception e) {
            log.warn("解析语音库 ID {} 失败，按原值播放：{}", voiceId, e.getMessage());
            return value;
        }
    }

    /**
     * 数字形态的语音 ID。带 {@code voice:} 前缀的一律按 ID 解析；
     * 裸数字只有在语音库查得到时才生效，查不到就当文件名用。
     */
    private Long parseVoiceId(String value) {
        String digits = value.startsWith(PREFIX) ? value.substring(PREFIX.length()) : value;
        if (!digits.matches("\\d{1,18}")) {
            return null;
        }
        try {
            return Long.parseLong(digits);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
