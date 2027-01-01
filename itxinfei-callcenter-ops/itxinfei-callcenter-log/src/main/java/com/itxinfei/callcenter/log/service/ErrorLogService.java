package com.itxinfei.callcenter.log.service;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.platform.dbs.service.BaseService;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.log.dbs.entity.LogError;
import com.itxinfei.callcenter.log.pojo.vo.ErrorLogVO;

/**
 * @author itxinfei（心飞为你飞）
 */
public interface ErrorLogService extends BaseService<LogError> {

    /**
     * 分页查询错误日志（DEC-17：出参用 VO，不裸返实体）
     *
     * @param queryWrapper 查询条件（含排序）
     * @return 分页的 VO 列表
     */
    Pg<ErrorLogVO> pageVO(QueryWrapper queryWrapper);
}
