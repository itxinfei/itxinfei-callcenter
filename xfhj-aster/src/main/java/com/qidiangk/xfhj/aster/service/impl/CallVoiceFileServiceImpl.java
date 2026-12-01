package com.qidiangk.xfhj.aster.service.impl;

import com.qidiangk.xfhj.aster.constants.CallRouteTargetEnum;
import com.qidiangk.xfhj.aster.constants.VoicePurposeEnum;
import com.qidiangk.xfhj.aster.dbs.dao.media.CallVoiceFileDao;
import com.qidiangk.xfhj.aster.dbs.dao.media.mapper.CallVoiceFileMapper;
import com.qidiangk.xfhj.aster.dbs.dao.route.CallRouteDao;
import com.qidiangk.xfhj.aster.dbs.dao.skill.CallSkillGroupDao;
import com.qidiangk.xfhj.aster.dbs.entity.media.CallVoiceFileDO;
import com.qidiangk.xfhj.aster.pojo.vo.media.VoiceFileQueryVO;
import com.qidiangk.xfhj.aster.service.ICallVoiceFileService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.qidiangk.xfhj.platform.dbs.service.impl.BaseServiceImpl;
import com.qidiangk.xfhj.platform.exception.JpowerError;
import com.qidiangk.xfhj.platform.exception.JpowerAssert;
import com.qidiangk.xfhj.platform.rsp.Pg;
import com.qidiangk.xfhj.platform.util.Fc;

import java.util.List;

/**
 * 语音文件服务实现
 *
 * @author 心飞
 */
@Service
@RequiredArgsConstructor
public class CallVoiceFileServiceImpl extends BaseServiceImpl<CallVoiceFileMapper, CallVoiceFileDO>
        implements ICallVoiceFileService {

    /**
     * 允许入库的音频格式。Asterisk 放音优先用 wav（8k/16k 单声道），mp3 需编译带解码模块才能直接播
     */
    private static final List<String> ALLOWED_FORMATS = List.of("wav", "mp3", "gsm", "sln");

    private static final int MAX_DURATION_MS = 3600 * 1000;

    private final CallVoiceFileDao callVoiceFileDao;
    private final CallRouteDao callRouteDao;
    private final CallSkillGroupDao callSkillGroupDao;

    @Override
    public Pg<CallVoiceFileDO> page(VoiceFileQueryVO query) {
        return callVoiceFileDao.page(query);
    }

    @Override
    public List<CallVoiceFileDO> listEnabled(Integer purpose) {
        JpowerAssert.isTrue(Fc.isNull(purpose) || purpose >= 0 && purpose <= 3, JpowerError.Business,
                "语音用途只能是 0-3");
        return callVoiceFileDao.listEnabled(purpose);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(CallVoiceFileDO voiceFile) {
        normalize(voiceFile);
        JpowerAssert.notTrue(callVoiceFileDao.existsName(voiceFile.getName(), null), JpowerError.Business,
                "语音文件名称已存在");
        if (Fc.isNull(voiceFile.getPurpose())) {
            voiceFile.setPurpose(VoicePurposeEnum.GENERAL);
        }
        if (Fc.isNull(voiceFile.getEnabled())) {
            voiceFile.setEnabled(Boolean.TRUE);
        }
        return save(voiceFile);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateVoiceFile(CallVoiceFileDO voiceFile) {
        JpowerAssert.notNull(voiceFile.getId(), JpowerError.Business, "语音文件ID不能为空");
        JpowerAssert.notNull(getById(voiceFile.getId()), JpowerError.Business, "语音文件不存在");
        normalize(voiceFile);
        JpowerAssert.notTrue(callVoiceFileDao.existsName(voiceFile.getName(), voiceFile.getId()), JpowerError.Business,
                "语音文件名称已存在");
        return updateById(voiceFile);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        JpowerAssert.notNull(getById(id), JpowerError.Business, "语音文件不存在");
        JpowerAssert.notTrue(callRouteDao.existsTarget(CallRouteTargetEnum.VOICE, id), JpowerError.Business,
                "语音文件仍被路由引用，请先调整路由目标");
        JpowerAssert.notTrue(callSkillGroupDao.existsVoice(id), JpowerError.Business,
                "语音文件仍被技能组的排队音或坐席音引用，请先调整技能组");
        return removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeEnabled(Long id, Boolean enabled) {
        JpowerAssert.notNull(enabled, JpowerError.Business, "启用状态不能为空");
        CallVoiceFileDO voiceFile = getById(id);
        JpowerAssert.notNull(voiceFile, JpowerError.Business, "语音文件不存在");
        voiceFile.setEnabled(enabled);
        return updateById(voiceFile);
    }

    private void normalize(CallVoiceFileDO voiceFile) {
        voiceFile.setName(Fc.isBlank(voiceFile.getName()) ? null : voiceFile.getName().trim());
        JpowerAssert.notNull(voiceFile.getName(), JpowerError.Business, "文件名称不能为空");
        JpowerAssert.notNull(voiceFile.getFileId(), JpowerError.Business, "文件ID不能为空");
        JpowerAssert.isTrue(voiceFile.getFileId() > 0, JpowerError.Business, "文件ID不合法");

        if (Fc.isNotBlank(voiceFile.getFormat())) {
            String format = voiceFile.getFormat().trim().toLowerCase();
            JpowerAssert.isTrue(ALLOWED_FORMATS.contains(format), JpowerError.Business,
                    "音频格式仅支持：" + String.join("/", ALLOWED_FORMATS));
            voiceFile.setFormat(format);
        }
        if (!Fc.isNull(voiceFile.getDuration())) {
            JpowerAssert.isTrue(voiceFile.getDuration() >= 0 && voiceFile.getDuration() <= MAX_DURATION_MS,
                    JpowerError.Business, "时长需在 0-" + MAX_DURATION_MS + " 毫秒之间");
        }
    }
}
