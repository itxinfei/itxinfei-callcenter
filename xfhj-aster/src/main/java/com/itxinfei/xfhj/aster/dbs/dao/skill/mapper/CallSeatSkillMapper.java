package com.itxinfei.xfhj.aster.dbs.dao.skill.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.xfhj.aster.dbs.entity.skill.CallSeatSkillDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.xfhj.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.xfhj.platform.dbs.mapper.JpowerBaseMapper;

/**
 * 坐席技能关系 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface CallSeatSkillMapper extends JpowerBaseMapper<CallSeatSkillDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return JpowerBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
