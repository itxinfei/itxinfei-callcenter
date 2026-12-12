package com.itxinfei.callcenter.aster.dbs.dao.media.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.media.CallVoiceFileDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.XfhjBaseMapper;

/**
 * 语音文件 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface CallVoiceFileMapper extends XfhjBaseMapper<CallVoiceFileDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return XfhjBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
