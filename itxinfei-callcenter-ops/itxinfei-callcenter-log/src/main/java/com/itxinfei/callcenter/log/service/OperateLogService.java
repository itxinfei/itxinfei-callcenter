package com.itxinfei.callcenter.log.service;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.log.dbs.entity.LogOperate;
import com.itxinfei.callcenter.log.pojo.vo.OperateLogVO;

/**
 * @author itxinfei（心飞为你飞）
 * @Date 2021/4/19 0019 19:15
 */
public interface OperateLogService extends BaseService<LogOperate> {

    /**
     * 分页查询操作日志（DEC-17：出参用 VO，不裸返实体）
     *
     * @param queryWrapper 查询条件（含排序）
     * @return 分页的 VO 列表
     */
    Pg<OperateLogVO> pageVO(QueryWrapper queryWrapper);
}
