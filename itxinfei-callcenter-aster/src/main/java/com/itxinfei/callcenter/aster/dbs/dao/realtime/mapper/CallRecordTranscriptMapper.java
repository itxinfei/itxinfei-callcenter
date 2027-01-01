package com.itxinfei.callcenter.aster.dbs.dao.realtime.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.realtime.CallRecordTranscriptDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 录音转写文本 Mapper
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface CallRecordTranscriptMapper extends CallcenterBaseMapper<CallRecordTranscriptDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return CallcenterBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
