package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.media.CallVoiceFileDO;
import com.itxinfei.callcenter.aster.pojo.vo.media.VoiceFileQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.media.VoiceFileVO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;

import java.util.List;

/**
 * 语音文件服务
 *
 * @author itxinfei（心飞为你飞）
 */
public interface ICallVoiceFileService extends BaseService<CallVoiceFileDO> {

    /**
     * 语音文件分页，出参为 {@link VoiceFileVO}（DEC-17：不再裸返实体）。
     */
    Pg<VoiceFileVO> page(VoiceFileQueryVO query);

    /**
     * 启用中的语音文件列表，出参为 {@link VoiceFileVO}
     */
    List<VoiceFileVO> listEnabled(Integer purpose);

    boolean create(CallVoiceFileDO voiceFile);

    boolean updateVoiceFile(CallVoiceFileDO voiceFile);

    boolean delete(Long id);

    boolean changeEnabled(Long id, Boolean enabled);

    /**
     * 语音文件详情，出参为 {@link VoiceFileVO}；不存在时抛业务异常
     */
    VoiceFileVO detail(Long id);
}
