package com.qidiangk.xfhj.aster.service;

import com.qidiangk.xfhj.aster.dbs.entity.cdr.CallInfoDO;
import top.jpower.core.dbs.service.BaseService;

public interface ICallInfoService extends BaseService<CallInfoDO> {

    void saveFile(Long fileId, String recordId);
}
