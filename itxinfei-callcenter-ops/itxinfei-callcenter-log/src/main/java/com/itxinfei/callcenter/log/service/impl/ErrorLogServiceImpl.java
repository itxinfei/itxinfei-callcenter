package com.itxinfei.callcenter.log.service.impl;

import lombok.AllArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.platform.dbs.service.impl.BaseServiceImpl;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.log.dbs.dao.mapper.LogErrorMapper;
import com.itxinfei.callcenter.log.dbs.entity.LogError;
import com.itxinfei.callcenter.log.pojo.vo.ErrorLogVO;
import com.itxinfei.callcenter.log.service.ErrorLogService;

/**
 * @author itxinfei（心飞为你飞）
 */
@Service
@AllArgsConstructor
public class ErrorLogServiceImpl extends BaseServiceImpl<LogErrorMapper, LogError> implements ErrorLogService {

    @Override
    public Pg<ErrorLogVO> pageVO(QueryWrapper queryWrapper) {
        Pg<LogError> pg = pg(queryWrapper);
        return Pg.of(pg.getTotal(), pg.getList().stream().map(this::toVO).toList());
    }

    /** DEC-17：实体转 VO，只搬运出参白名单字段（同名字段一次拷贝，时间格式由 VO 注解决定） */
    private ErrorLogVO toVO(LogError row) {
        ErrorLogVO vo = new ErrorLogVO();
        BeanUtils.copyProperties(row, vo);
        return vo;
    }
}
