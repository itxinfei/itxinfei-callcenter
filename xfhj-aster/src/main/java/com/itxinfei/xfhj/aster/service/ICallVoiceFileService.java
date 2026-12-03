package com.itxinfei.xfhj.aster.service;

import com.itxinfei.xfhj.aster.dbs.entity.media.CallVoiceFileDO;
import com.itxinfei.xfhj.aster.pojo.vo.media.VoiceFileQueryVO;
import com.itxinfei.xfhj.platform.dbs.service.BaseService;
import com.itxinfei.xfhj.platform.rsp.Pg;

import java.util.List;

/**
 * 语音文件服务
 *
 * @author 心飞
 */
public interface ICallVoiceFileService extends BaseService<CallVoiceFileDO> {

    Pg<CallVoiceFileDO> page(VoiceFileQueryVO query);

    List<CallVoiceFileDO> listEnabled(Integer purpose);

    boolean create(CallVoiceFileDO voiceFile);

    boolean updateVoiceFile(CallVoiceFileDO voiceFile);

    boolean delete(Long id);

    boolean changeEnabled(Long id, Boolean enabled);
}
