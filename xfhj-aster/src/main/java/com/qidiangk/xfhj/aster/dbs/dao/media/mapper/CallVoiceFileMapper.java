package com.qidiangk.xfhj.aster.dbs.dao.media.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.qidiangk.xfhj.aster.dbs.entity.media.CallVoiceFileDO;
import org.apache.ibatis.annotations.Mapper;
import com.qidiangk.xfhj.platform.dbs.config.annotation.NoSqlLog;
import com.qidiangk.xfhj.platform.dbs.mapper.JpowerBaseMapper;

/**
 * 语音文件 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface CallVoiceFileMapper extends JpowerBaseMapper<CallVoiceFileDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return JpowerBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
