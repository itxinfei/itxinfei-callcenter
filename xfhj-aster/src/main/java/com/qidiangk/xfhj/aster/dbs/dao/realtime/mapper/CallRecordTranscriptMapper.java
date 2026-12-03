package com.qidiangk.xfhj.aster.dbs.dao.realtime.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.qidiangk.xfhj.aster.dbs.entity.realtime.CallRecordTranscriptDO;
import org.apache.ibatis.annotations.Mapper;
import com.qidiangk.xfhj.platform.dbs.config.annotation.NoSqlLog;
import com.qidiangk.xfhj.platform.dbs.mapper.JpowerBaseMapper;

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
