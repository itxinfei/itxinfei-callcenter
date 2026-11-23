package com.qidiangk.smart.aster.dbs.dao.media.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.qidiangk.smart.aster.dbs.entity.media.CallVoiceFileDO;
import org.apache.ibatis.annotations.Mapper;
import top.jpower.core.dbs.config.annotation.NoSqlLog;
import top.jpower.core.dbs.dbs.dao.mapper.base.JpowerBaseMapper;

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
