package com.itxinfei.callcenter.aster.service.support;

import com.itxinfei.callcenter.aster.constants.VoicePurposeEnum;
import com.itxinfei.callcenter.platform.util.Fc;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 录音告知音解析：按租户设置决定这通电话接通后要不要先播一段合规提示音。
 *
 * <p>口径（Q3 定稿）：开关缺省视为【开】——新租户什么都没配也要播；
 * 只有租户在自己设置里显式关掉才不播。音频文件取自语音库（call_voice_file），
 * 存主键 ID，运行时换成 Asterisk 本地落地路径 {@code /data/voice/<fileId>}。</p>
 *
 * <p>配置键（tb_core_tenant.config JSON，租户管理页可改）：
 * <ul>
 *   <li>{@code recordNoticeEnabled}：true/false，缺省 true</li>
 *   <li>{@code recordNoticeFileId}：语音库记录 ID（字符串），空则不播</li>
 * </ul>
 * 开关开着但没配文件 → 不下发通道变量，dialplan 自然跳过，不报错。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RecordNoticeResolver {

    /** 租户设置键：录音告知音总开关，缺省开 */
    public static final String KEY_ENABLED = "recordNoticeEnabled";
    /** 租户设置键：告知音使用的语音库记录 ID */
    public static final String KEY_FILE_ID = "recordNoticeFileId";

    private static final String PREFIX = "voice:";

    private final TenantConfigReader tenantConfigReader;
    private final VoicePathResolver voicePathResolver;

    /**
     * 解析本通通话的告知音通道变量值；返回空串表示不播。
     *
     * @param tenantCode 租户编码
     * @return Asterisk 可播的本地路径，如 {@code /data/voice/1234567890}；不播时返回空串
     */
    public String resolveNoticeFile(String tenantCode) {
        Map<String, String> config;
        try {
            config = tenantConfigReader.read(tenantCode);
        } catch (Exception e) {
            // system 服务抖动不能影响外呼：读不到设置就当没配，不播告知音
            log.warn("[告知音] 读取租户设置失败，本次不播：tenant={}, error={}", tenantCode, e.getMessage());
            return "";
        }
        if (config == null || config.isEmpty()) {
            // 没有任何设置：开关按缺省=开，但没有指定音频文件，只能不播
            return "";
        }
        if (!isEnabled(config)) {
            return "";
        }
        String fileId = Fc.trim(config.get(KEY_FILE_ID));
        if (Fc.isBlank(fileId)) {
            return "";
        }
        try {
            // 数字或 voice:<id> 都能解析成落地路径；文件不存在时 resolver 会原样返回，dialplan 播放失败也不影响通话
            return voicePathResolver.resolve(PREFIX + fileId);
        } catch (Exception e) {
            log.warn("[告知音] 解析语音文件失败，本次不播：fileId={}, error={}", fileId, e.getMessage());
            return "";
        }
    }

    /**
     * 开关判定：缺省 true；仅显式 false / 0 / 否 视为关闭。
     */
    private boolean isEnabled(Map<String, String> config) {
        String value = Fc.trim(config.get(KEY_ENABLED));
        if (Fc.isBlank(value)) {
            return true;
        }
        String lower = value.toLowerCase();
        return !(lower.equals("false") || lower.equals("0") || lower.equals("no")
                || lower.equals("off") || lower.equals("否"));
    }

    /**
     * 语音用途是否属于告知音（供后续按用途筛选音频文件用）。
     */
    public static boolean isNoticePurpose(Integer purpose) {
        return Fc.equalsValue(purpose, VoicePurposeEnum.NOTICE.getValue());
    }
}
