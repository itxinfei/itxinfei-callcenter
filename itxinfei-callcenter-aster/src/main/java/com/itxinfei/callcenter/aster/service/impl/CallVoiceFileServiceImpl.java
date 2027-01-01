package com.itxinfei.callcenter.aster.service.impl;

import com.itxinfei.callcenter.aster.constants.CallRouteTargetEnum;
import com.itxinfei.callcenter.aster.constants.VoicePurposeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.media.CallVoiceFileDao;
import com.itxinfei.callcenter.aster.dbs.dao.media.mapper.CallVoiceFileMapper;
import com.itxinfei.callcenter.aster.dbs.dao.route.CallRouteDao;
import com.itxinfei.callcenter.aster.dbs.dao.skill.CallSkillGroupDao;
import com.itxinfei.callcenter.aster.dbs.entity.media.CallVoiceFileDO;
import com.itxinfei.callcenter.aster.pojo.vo.media.VoiceFileQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.media.VoiceFileVO;
import com.itxinfei.callcenter.aster.service.ICallVoiceFileService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.exception.CallcenterError;
import com.itxinfei.callcenter.platform.exception.CallcenterAssert;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.List;

/**
 * 语音文件服务实现
 *
 * @author itxinfei（心飞为你飞）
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
    public Pg<VoiceFileVO> page(VoiceFileQueryVO query) {
        Pg<CallVoiceFileDO> source = callVoiceFileDao.page(query);
        return Pg.of(source.getTotal(), source.getList().stream().map(this::toVO).toList());
    }

    @Override
    public List<VoiceFileVO> listEnabled(Integer purpose) {
        CallcenterAssert.isTrue(Fc.isNull(purpose) || purpose >= 0 && purpose <= 3, CallcenterError.Business,
                "语音用途只能是 0-3");
        return callVoiceFileDao.listEnabled(purpose).stream().map(this::toVO).toList();
    }

    @Override
    public VoiceFileVO detail(Long id) {
        return toVO(loadById(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean create(CallVoiceFileDO voiceFile) {
        normalize(voiceFile);
        CallcenterAssert.notTrue(callVoiceFileDao.existsName(voiceFile.getName(), null), CallcenterError.Business,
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
        CallcenterAssert.notNull(voiceFile.getId(), CallcenterError.Business, "语音文件ID不能为空");
        CallcenterAssert.notNull(getById(voiceFile.getId()), CallcenterError.Business, "语音文件不存在");
        normalize(voiceFile);
        CallcenterAssert.notTrue(callVoiceFileDao.existsName(voiceFile.getName(), voiceFile.getId()), CallcenterError.Business,
                "语音文件名称已存在");
        return updateById(voiceFile);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        CallcenterAssert.notNull(getById(id), CallcenterError.Business, "语音文件不存在");
        CallcenterAssert.notTrue(callRouteDao.existsTarget(CallRouteTargetEnum.VOICE, id), CallcenterError.Business,
                "语音文件仍被路由引用，请先调整路由目标");
        CallcenterAssert.notTrue(callSkillGroupDao.existsVoice(id), CallcenterError.Business,
                "语音文件仍被技能组的排队音或坐席音引用，请先调整技能组");
        return removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeEnabled(Long id, Boolean enabled) {
        CallcenterAssert.notNull(enabled, CallcenterError.Business, "启用状态不能为空");
        CallVoiceFileDO voiceFile = getById(id);
        CallcenterAssert.notNull(voiceFile, CallcenterError.Business, "语音文件不存在");
        voiceFile.setEnabled(enabled);
        return updateById(voiceFile);
    }

    private void normalize(CallVoiceFileDO voiceFile) {
        voiceFile.setName(Fc.isBlank(voiceFile.getName()) ? null : voiceFile.getName().trim());
        CallcenterAssert.notNull(voiceFile.getName(), CallcenterError.Business, "文件名称不能为空");
        CallcenterAssert.notNull(voiceFile.getFileId(), CallcenterError.Business, "文件ID不能为空");
        CallcenterAssert.isTrue(voiceFile.getFileId() > 0, CallcenterError.Business, "文件ID不合法");

        if (Fc.isNotBlank(voiceFile.getFormat())) {
            String format = voiceFile.getFormat().trim().toLowerCase();
            CallcenterAssert.isTrue(ALLOWED_FORMATS.contains(format), CallcenterError.Business,
                    "音频格式仅支持：" + String.join("/", ALLOWED_FORMATS));
            voiceFile.setFormat(format);
        }
        if (!Fc.isNull(voiceFile.getDuration())) {
            CallcenterAssert.isTrue(voiceFile.getDuration() >= 0 && voiceFile.getDuration() <= MAX_DURATION_MS,
                    CallcenterError.Business, "时长需在 0-" + MAX_DURATION_MS + " 毫秒之间");
        }
    }

    private CallVoiceFileDO loadById(Long id) {
        CallVoiceFileDO voiceFile = getById(id);
        CallcenterAssert.notNull(voiceFile, CallcenterError.Business, "语音文件不存在");
        return voiceFile;
    }

    /**
     * DEC-17：对外只给 VO，基类内部字段不再出现在响应里。
     */
    private VoiceFileVO toVO(CallVoiceFileDO voiceFile) {
        VoiceFileVO vo = new VoiceFileVO();
        BeanUtils.copyProperties(voiceFile, vo);
        return vo;
    }
}
