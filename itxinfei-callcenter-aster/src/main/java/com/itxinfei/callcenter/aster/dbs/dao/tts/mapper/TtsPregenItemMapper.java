package com.itxinfei.callcenter.aster.dbs.dao.tts.mapper;

import com.itxinfei.callcenter.aster.dbs.entity.tts.TtsPregenItemDO;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * TTS 预生成明细 Mapper。
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface TtsPregenItemMapper extends CallcenterBaseMapper<TtsPregenItemDO> {

    /**
     * 抢占明细：待处理或失败的条目可被重新执行（重试复用同一入口）。
     *
     * @return 抢到返回 1，其它执行者已在跑返回 0
     */
    @Update("UPDATE tts_pregen_item SET status = 1, update_time = NOW() "
            + "WHERE id = #{id} AND status IN (0, 3) AND delete_time = 0")
    int claim(@Param("id") Long id);

    /**
     * 重试失败项：只把失败条目放回待处理并累加重试次数，成功条目保持不动，避免重复入库。
     */
    @Update("UPDATE tts_pregen_item SET status = 0, error_message = '', retry_count = retry_count + 1, "
            + "update_time = NOW() WHERE task_id = #{taskId} AND status = 3 AND delete_time = 0")
    int resetFailedForRetry(@Param("taskId") Long taskId);

    /**
     * 崩溃恢复：把中断时停在「执行中」的条目放回待处理，随任务一起重跑。
     */
    @Update("UPDATE tts_pregen_item SET status = 0, update_time = NOW() "
            + "WHERE task_id = #{taskId} AND status = 1 AND delete_time = 0")
    int resetRunning(@Param("taskId") Long taskId);
}
