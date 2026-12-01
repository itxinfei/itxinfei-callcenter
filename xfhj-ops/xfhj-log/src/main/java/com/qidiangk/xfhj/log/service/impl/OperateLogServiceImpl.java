package com.qidiangk.xfhj.log.service.impl;

import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import com.qidiangk.xfhj.platform.dbs.service.impl.BaseServiceImpl;
import com.qidiangk.xfhj.log.dbs.dao.mapper.LogOperateMapper;
import com.qidiangk.xfhj.log.dbs.entity.LogOperate;
import com.qidiangk.xfhj.log.service.OperateLogService;

/**
 * @Author mr.g
 * @Date 2021/4/19 0019 19:15
 */
@Service
@AllArgsConstructor
public class OperateLogServiceImpl extends BaseServiceImpl<LogOperateMapper, LogOperate> implements OperateLogService {

}
