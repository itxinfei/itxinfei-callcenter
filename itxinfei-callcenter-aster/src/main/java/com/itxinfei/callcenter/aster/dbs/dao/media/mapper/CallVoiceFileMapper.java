package com.itxinfei.callcenter.aster.dbs.dao.media.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.media.CallVoiceFileDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 语音文件 Mapper
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface CallVoiceFileMapper extends CallcenterBaseMapper<CallVoiceFileDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return CallcenterBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
