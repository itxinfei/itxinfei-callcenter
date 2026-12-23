package com.itxinfei.callcenter.log.service.impl;

import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.log.dbs.dao.mapper.LogOperateMapper;
import com.itxinfei.callcenter.log.dbs.entity.LogOperate;
import com.itxinfei.callcenter.log.service.OperateLogService;

/**
 * @Author 心飞为你飞
 * @Date 2021/4/19 0019 19:15
 */
@Service
@AllArgsConstructor
public class OperateLogServiceImpl extends BaseServiceImpl<LogOperateMapper, LogOperate> implements OperateLogService {

}
