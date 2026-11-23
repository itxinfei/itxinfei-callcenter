package com.qidiangk.smart.aster.service;

import com.qidiangk.smart.aster.dbs.entity.media.CallVoiceFileDO;
import com.qidiangk.smart.aster.pojo.vo.media.VoiceFileQueryVO;
import top.jpower.core.dbs.service.BaseService;
import top.jpower.core.util.rsp.Pg;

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
