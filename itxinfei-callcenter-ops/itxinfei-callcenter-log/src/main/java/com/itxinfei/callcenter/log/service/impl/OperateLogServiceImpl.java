package com.itxinfei.callcenter.log.service.impl;

import lombok.AllArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.log.dbs.dao.mapper.LogOperateMapper;
import com.itxinfei.callcenter.log.dbs.entity.LogOperate;
import com.itxinfei.callcenter.log.pojo.vo.OperateLogVO;
import com.itxinfei.callcenter.log.service.OperateLogService;

/**
 * @Author 心飞为你飞
 * @Date 2021/4/19 0019 19:15
 */
@Service
@AllArgsConstructor
public class OperateLogServiceImpl extends BaseServiceImpl<LogOperateMapper, LogOperate> implements OperateLogService {

    @Override
    public Pg<OperateLogVO> pageVO(QueryWrapper queryWrapper) {
        Pg<LogOperate> pg = pg(queryWrapper);
        return Pg.of(pg.getTotal(), pg.getList().stream().map(this::toVO).toList());
    }

    /** DEC-17：实体转 VO，只搬运出参白名单字段（同名字段一次拷贝，时间格式由 VO 注解决定） */
    private OperateLogVO toVO(LogOperate row) {
        OperateLogVO vo = new OperateLogVO();
        BeanUtils.copyProperties(row, vo);
        return vo;
    }
}
