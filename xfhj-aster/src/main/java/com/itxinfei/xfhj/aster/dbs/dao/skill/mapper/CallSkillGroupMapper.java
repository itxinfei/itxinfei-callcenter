package com.itxinfei.xfhj.aster.dbs.dao.skill.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.xfhj.aster.dbs.entity.skill.CallSkillGroupDO;
import org.apache.ibatis.annotations.Mapper;
import com.itxinfei.xfhj.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.xfhj.platform.dbs.mapper.JpowerBaseMapper;

/**
 * 技能组 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface CallSkillGroupMapper extends JpowerBaseMapper<CallSkillGroupDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return JpowerBaseMapper.super.selectCountByQuery(queryWrapper);
    }
}
