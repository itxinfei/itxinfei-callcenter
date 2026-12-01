package com.qidiangk.xfhj.aster.dbs.dao.number.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.qidiangk.xfhj.aster.dbs.entity.number.CallDidDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Update;
import com.qidiangk.xfhj.platform.dbs.config.annotation.NoSqlLog;
import com.qidiangk.xfhj.platform.dbs.mapper.JpowerBaseMapper;

/**
 * DID Mapper
 *
 * @author 心飞
 */
@Mapper
public interface CallDidMapper extends JpowerBaseMapper<CallDidDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return JpowerBaseMapper.super.selectCountByQuery(queryWrapper);
    }

    /**
     * 全字段更新：route_id 需要支持清空，updateById 会忽略 null。
     * 租户不允许修改，因此不出现在 SET 中。
     */
    @Update("""
            UPDATE call_did SET
                phone = #{phone},
                trunk_id = #{trunkId},
                route_id = #{routeId,jdbcType=BIGINT},
                description = #{description,jdbcType=VARCHAR},
                enabled = #{enabled}
            WHERE id = #{id} AND delete_time = 0
            """)
    int updateAllFields(CallDidDO did);
}
