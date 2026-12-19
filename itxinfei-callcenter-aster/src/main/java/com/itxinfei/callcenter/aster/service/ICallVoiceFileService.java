package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.media.CallVoiceFileDO;
import com.itxinfei.callcenter.aster.pojo.vo.media.VoiceFileQueryVO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;

import java.util.List;

/**
 * 语音文件服务
 *
 * @author itxinfei
 */
public interface ICallVoiceFileService extends BaseService<CallVoiceFileDO> {

    Pg<CallVoiceFileDO> page(VoiceFileQueryVO query);

    List<CallVoiceFileDO> listEnabled(Integer purpose);

    boolean create(CallVoiceFileDO voiceFile);

    boolean updateVoiceFile(CallVoiceFileDO voiceFile);

    boolean delete(Long id);

    boolean changeEnabled(Long id, Boolean enabled);
}
