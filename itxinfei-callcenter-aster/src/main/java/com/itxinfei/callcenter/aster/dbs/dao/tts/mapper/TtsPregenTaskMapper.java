package com.itxinfei.callcenter.aster.dbs.dao.tts.mapper;

import com.itxinfei.callcenter.aster.dbs.entity.tts.TtsPregenTaskDO;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * TTS 预生成批次 Mapper。
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface TtsPregenTaskMapper extends CallcenterBaseMapper<TtsPregenTaskDO> {

    /**
     * 抢占任务：只有仍是「待处理」的批次才能被本执行者接管，防止多实例/重复触发重跑。
     *
     * @return 抢到返回 1，已被抢走返回 0
     */
    @Update("UPDATE tts_pregen_task SET status = 1, update_time = NOW() "
            + "WHERE id = #{id} AND status = 0 AND delete_time = 0")
    int claim(@Param("id") Long id);

    /**
     * 回写汇总计数与状态。
     */
    @Update("UPDATE tts_pregen_task SET status = #{status}, success_count = #{successCount}, "
            + "failed_count = #{failedCount}, update_time = NOW() WHERE id = #{id}")
    int refreshStats(@Param("id") Long id, @Param("status") Integer status,
                     @Param("successCount") Integer successCount, @Param("failedCount") Integer failedCount);
}
