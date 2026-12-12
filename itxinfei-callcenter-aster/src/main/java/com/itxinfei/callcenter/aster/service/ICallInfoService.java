package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;

public interface ICallInfoService extends BaseService<CallInfoDO> {

    void saveFile(Long fileId, String recordId);

    /**
     * 取某段录音已经落到对象存储的 fileId。
     *
     * <p>返回非空说明这个 recordId 之前已经上传过，调用方应跳过重复上传，
     * 否则 Asterisk 重试和补传脚本重跑会不断堆出没人引用的孤儿对象。</p>
     *
     * @param recordId Asterisk 录音 id
     * @return 已上传的 fileId，从未上传过返回 {@code null}
     */
    Long getUploadedFileId(String recordId);
}
