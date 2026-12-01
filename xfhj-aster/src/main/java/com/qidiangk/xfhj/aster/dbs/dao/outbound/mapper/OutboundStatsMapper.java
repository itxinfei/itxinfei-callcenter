package com.qidiangk.xfhj.aster.dbs.dao.outbound.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.qidiangk.xfhj.aster.dbs.entity.ivr.OutTaskCallDO;
import com.qidiangk.xfhj.aster.pojo.vo.outbound.OutboundTaskCountVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.qidiangk.xfhj.platform.dbs.config.annotation.NoSqlLog;
import com.qidiangk.xfhj.platform.dbs.mapper.JpowerBaseMapper;

import java.util.List;

/**
 * 外呼号码量聚合。原生 SQL 不会被租户工厂改写，租户条件必须显式传。
 *
 * @author 心飞
 */
@Mapper
public interface OutboundStatsMapper extends JpowerBaseMapper<OutTaskCallDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return JpowerBaseMapper.super.selectCountByQuery(queryWrapper);
    }

    @Select("""
            SELECT task_id AS taskId,
                   COUNT(1) AS total,
                   SUM(CASE WHEN status = 0 THEN 1 ELSE 0 END) AS waitCount,
                   SUM(CASE WHEN status = 1 THEN 1 ELSE 0 END) AS playedCount,
                   SUM(CASE WHEN status = 2 THEN 1 ELSE 0 END) AS playingCount
            FROM ivr_out_task_call
            WHERE delete_time = 0
              AND (#{tenantCode} IS NULL OR tenant_code = #{tenantCode})
            GROUP BY task_id
            """)
    List<OutboundTaskCountVO> countByTask(@Param("tenantCode") String tenantCode);
}
