package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.constants.CallRouteTargetEnum;
import com.itxinfei.callcenter.aster.constants.VoicePurposeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.media.CallVoiceFileDao;
import com.itxinfei.callcenter.aster.dbs.dao.media.mapper.CallVoiceFileMapper;
import com.itxinfei.callcenter.aster.dbs.dao.route.CallRouteDao;
import com.itxinfei.callcenter.aster.dbs.dao.skill.CallSkillGroupDao;
import com.itxinfei.callcenter.aster.dbs.entity.media.CallVoiceFileDO;
import com.itxinfei.callcenter.aster.pojo.vo.media.VoiceFileQueryVO;
import com.itxinfei.callcenter.aster.service.ICallVoiceFileService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.exception.XfhjError;
import com.itxinfei.callcenter.platform.exception.XfhjAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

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
        XfhjAssert.isTrue(Fc.isNull(purpose) || purpose >= 0 && purpose <= 3, XfhjError.Business,
                "语音用途只能是 0-3");
        return callVoiceFileDao.listEnabled(purpose);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(CallVoiceFileDO voiceFile) {
        normalize(voiceFile);
        XfhjAssert.notTrue(callVoiceFileDao.existsName(voiceFile.getName(), null), XfhjError.Business,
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
        XfhjAssert.notNull(voiceFile.getId(), XfhjError.Business, "语音文件ID不能为空");
        XfhjAssert.notNull(getById(voiceFile.getId()), XfhjError.Business, "语音文件不存在");
        normalize(voiceFile);
        XfhjAssert.notTrue(callVoiceFileDao.existsName(voiceFile.getName(), voiceFile.getId()), XfhjError.Business,
                "语音文件名称已存在");
        return updateById(voiceFile);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        XfhjAssert.notNull(getById(id), XfhjError.Business, "语音文件不存在");
        XfhjAssert.notTrue(callRouteDao.existsTarget(CallRouteTargetEnum.VOICE, id), XfhjError.Business,
                "语音文件仍被路由引用，请先调整路由目标");
        XfhjAssert.notTrue(callSkillGroupDao.existsVoice(id), XfhjError.Business,
                "语音文件仍被技能组的排队音或坐席音引用，请先调整技能组");
        return removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeEnabled(Long id, Boolean enabled) {
        XfhjAssert.notNull(enabled, XfhjError.Business, "启用状态不能为空");
        CallVoiceFileDO voiceFile = getById(id);
        XfhjAssert.notNull(voiceFile, XfhjError.Business, "语音文件不存在");
        voiceFile.setEnabled(enabled);
        return updateById(voiceFile);
    }

    private void normalize(CallVoiceFileDO voiceFile) {
        voiceFile.setName(Fc.isBlank(voiceFile.getName()) ? null : voiceFile.getName().trim());
        XfhjAssert.notNull(voiceFile.getName(), XfhjError.Business, "文件名称不能为空");
        XfhjAssert.notNull(voiceFile.getFileId(), XfhjError.Business, "文件ID不能为空");
        XfhjAssert.isTrue(voiceFile.getFileId() > 0, XfhjError.Business, "文件ID不合法");

        if (Fc.isNotBlank(voiceFile.getFormat())) {
            String format = voiceFile.getFormat().trim().toLowerCase();
            XfhjAssert.isTrue(ALLOWED_FORMATS.contains(format), XfhjError.Business,
                    "音频格式仅支持：" + String.join("/", ALLOWED_FORMATS));
            voiceFile.setFormat(format);
        }
        if (!Fc.isNull(voiceFile.getDuration())) {
            XfhjAssert.isTrue(voiceFile.getDuration() >= 0 && voiceFile.getDuration() <= MAX_DURATION_MS,
                    XfhjError.Business, "时长需在 0-" + MAX_DURATION_MS + " 毫秒之间");
        }
    }
}
