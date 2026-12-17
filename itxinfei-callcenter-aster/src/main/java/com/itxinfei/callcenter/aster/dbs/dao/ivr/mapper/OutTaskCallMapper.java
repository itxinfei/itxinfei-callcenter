package com.itxinfei.callcenter.aster.dbs.dao.ivr.mapper;

import com.itxinfei.callcenter.aster.dbs.entity.ivr.OutTaskCallDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

import java.time.LocalDateTime;

/**
 * @author mr.g
 */
@Mapper
public interface OutTaskCallMapper extends CallcenterBaseMapper<OutTaskCallDO> {

    /**
     * 某任务当前处于「拨打中」的号码数量，用于控制机器人并发。
     */
    @NoSqlLog
    @Select("""
            SELECT COUNT(*)
              FROM ivr_out_task_call
             WHERE task_id = #{taskId}
               AND status = 2
            """)
    int countPlaying(@Param("taskId") Long taskId);

    /**
     * 某条线路（跨任务）当前处于「拨打中」的呼叫数，用于线路并发配比。
     * <p>同一条中继可能被多个任务共用，所以不限定 task_id。</p>
     */
    @NoSqlLog
    @Select("""
            SELECT COUNT(*)
              FROM ivr_out_task_call
             WHERE line_id = #{lineId}
               AND status = 2
            """)
    int countPlayingByLine(@Param("lineId") String lineId);

    /**
     * Originate 成功：回写通道唯一 ID 并把拨打次数加一。
     * <p>只对仍处于「拨打中」且还没有通道 ID 的记录生效，重复事件不会重复计数。
     */
    @NoSqlLog
    @Update("""
            UPDATE ivr_out_task_call
               SET linked_id = #{linkedId},
                   call_time = COALESCE(call_time, #{callTime}),
                   count = IFNULL(count, 0) + 1
             WHERE id = #{id}
               AND status = 2
               AND linked_id IS NULL
            """)
    int markOriginated(@Param("id") Long id,
                       @Param("linkedId") String linkedId,
                       @Param("callTime") LocalDateTime callTime);

    /**
     * Originate 失败：只还原仍处于「拨打中」的记录，避免覆盖呼叫结束后写入的结果。
     */
    @NoSqlLog
    @Update("""
            UPDATE ivr_out_task_call
               SET status = #{status}
             WHERE id = #{id}
               AND status = 2
            """)
    int restorePlaying(@Param("id") Long id, @Param("status") Integer status);

    /**
     * 挂机：把「拨打中」改成「已拨打」并写入结果。
     */
    @NoSqlLog
    @Update("""
            UPDATE ivr_out_task_call
               SET status = 1,
                   call_result = #{result}
             WHERE id = #{id}
               AND status = 2
            """)
    int finishCall(@Param("id") Long id, @Param("result") Integer result);

    /**
     * 根据通道 linkedId 找当前拨打中的号码记录。
     * <p>调度器写入的是 Originate 通道的 uniqueId；部分桥接场景下 Hangup 的 linkedId 与它不同，
     * 监听器会用 Hangup 的 uniqueId 再查一次。
     */
    @NoSqlLog
    @Select("""
            SELECT id
              FROM ivr_out_task_call
             WHERE linked_id = #{linkedId}
               AND status = 2
             LIMIT 1
            """)
    Long selectPlayingIdByLinkedId(@Param("linkedId") String linkedId);

    /**
     * 取该通通话的挂断状态（call_info.hangup_state），用来判断 AMD 是否已判机器应答。
     * <p>AMI 线程没有租户上下文，走显式 SQL 不依赖 TenantBroker。</p>
     */
    @NoSqlLog
    @Select("""
            SELECT hangup_state
              FROM call_info
             WHERE linked_id = #{linkedId}
               AND delete_time = 0
             LIMIT 1
            """)
    Integer selectHangupStateByLinkedId(@Param("linkedId") String linkedId);

    /**
     * 回收长时间停留在「拨打中」的记录：进程崩溃、AMI 事件丢失或通道未正常挂机时，
     * 号码会一直占着并发位。超过阈值仍未回写，按异常结束处理，释放并发位。
     * <p>占用动作（{@code markPlaying}）会在同一句 UPDATE 里同时写 status=2 和 call_time，
     * 所以 status=2 且 call_time 为空的记录不可能是正在发起的呼叫，而是历史遗留或写库异常，
     * 必须一并回收，否则这些号码永远不会释放并发位。call_time 有值时仍按阈值判断，避免误伤长通话。
     */
    @NoSqlLog
    @Update("""
            UPDATE ivr_out_task_call
               SET status = 1,
                   call_result = 9999
             WHERE status = 2
               AND (call_time IS NULL OR call_time < #{threshold})
            """)
    int recoverStalePlaying(@Param("threshold") LocalDateTime threshold);

}
