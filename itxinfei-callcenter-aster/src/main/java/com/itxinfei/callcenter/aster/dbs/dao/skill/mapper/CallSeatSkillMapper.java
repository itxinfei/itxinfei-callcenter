package com.itxinfei.callcenter.aster.dbs.dao.skill.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.skill.CallSeatSkillDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 坐席技能关系 Mapper
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface CallSeatSkillMapper extends CallcenterBaseMapper<CallSeatSkillDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return CallcenterBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
