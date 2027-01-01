package com.itxinfei.callcenter.aster.dbs.dao.skill.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.skill.CallSkillGroupDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 技能组 Mapper
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface CallSkillGroupMapper extends CallcenterBaseMapper<CallSkillGroupDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return CallcenterBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
