package com.itxinfei.callcenter.aster.dbs.dao.ivr.mapper;

import com.mybatisflex.core.FlexConsts;
import com.mybatisflex.core.provider.EntitySqlProvider;
import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.ivr.OutTaskDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.ResultMap;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

import java.util.List;

/**
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface OutTaskMapper extends CallcenterBaseMapper<OutTaskDO> {

    /**
     * 查询
     */
    @NoSqlLog
    @ResultMap("com.itxinfei.callcenter.aster.dbs.entity.ivr.OutTaskDO")
    @SelectProvider(type = EntitySqlProvider.class, method = "selectListByQuery")
    List<OutTaskDO> selectListIdTimes(@Param(FlexConsts.QUERY) QueryWrapper queryWrapper);

    /**
     * 标记任务启动过（手动启动、定时启动都会写入）。
     */
    @NoSqlLog
    @Update("""
            UPDATE ivr_out_task
               SET auto_started = 1
             WHERE id = #{id}
               AND delete_time = 0
            """)
    int markStarted(@Param("id") Long id);

    /**
     * 定时启动的原子占位：只有未开始、从未启动过、未删除的任务才能被拉起来。
     */
    @NoSqlLog
    @Update("""
            UPDATE ivr_out_task
               SET status = 1,
                   auto_started = 1
             WHERE id = #{id}
               AND status = 0
               AND auto_started = 0
               AND delete_time = 0
            """)
    int activateTimed(@Param("id") Long id);

    /**
     * 任务结束后重新导入号码时，允许定时任务在下一个时间窗重新自动拉起。
     */
    @NoSqlLog
    @Update("""
            UPDATE ivr_out_task
               SET auto_started = 0
             WHERE id = #{id}
               AND delete_time = 0
            """)
    int resetAutoStarted(@Param("id") Long id);

    /**
     * 调度器自动结束：只结束仍处于进行中的任务，避免覆盖人工暂停/结束的状态。
     */
    @NoSqlLog
    @Update("""
            UPDATE ivr_out_task
               SET status = 2
             WHERE id = #{id}
               AND status = 1
               AND delete_time = 0
            """)
    int finishRunning(@Param("id") Long id);

}
