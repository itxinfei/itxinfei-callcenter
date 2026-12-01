package com.qidiangk.xfhj.aster.dbs.dao.skill.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.qidiangk.xfhj.aster.dbs.entity.skill.CallSkillGroupDO;
import org.apache.ibatis.annotations.Mapper;
import com.qidiangk.xfhj.platform.dbs.config.annotation.NoSqlLog;
import com.qidiangk.xfhj.platform.dbs.mapper.JpowerBaseMapper;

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
