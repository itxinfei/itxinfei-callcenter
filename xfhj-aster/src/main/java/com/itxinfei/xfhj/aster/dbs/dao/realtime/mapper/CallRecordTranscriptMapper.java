package com.itxinfei.xfhj.aster.dbs.dao.realtime.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.xfhj.aster.dbs.entity.realtime.CallRecordTranscriptDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.xfhj.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.xfhj.platform.dbs.mapper.JpowerBaseMapper;

/**
 * 录音转写文本 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface CallRecordTranscriptMapper extends JpowerBaseMapper<CallRecordTranscriptDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return JpowerBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
