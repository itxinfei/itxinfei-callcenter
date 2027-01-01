package com.itxinfei.callcenter.aster.dbs.dao.realtime.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.itxinfei.callcenter.aster.dbs.entity.realtime.CallRealtimeTurnDO;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * 实时对话轮次留档 Mapper。
 *
 * <p>写入统一走基类 {@code insert}（由 DAO 调用），这里只放按通话/通道的查询。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface CallRealtimeTurnMapper extends CallcenterBaseMapper<CallRealtimeTurnDO> {

    /**
     * 某通电话的轮次留档，按轮次序号升序（通话记录页还原对话用）。
     *
     * @param linkedId 通话 UniqueID，对应 call_info.linked_id
     */
    @Select("""
            SELECT id, tenant_code, agent_id, linked_id, channel_name, seq,
                   user_text, bot_text, interrupted, create_time
              FROM call_realtime_turn
             WHERE linked_id = #{linkedId}
               AND delete_time = 0
             ORDER BY seq ASC, id ASC
             """)
    java.util.List<CallRealtimeTurnDO> listByLinkedId(@Param("linkedId") String linkedId);

    /**
     * 按通道名查最近一段通话的轮次（链路排查用，通道名比 linkedId 好取）。
     */
    @Select("""
            SELECT id, tenant_code, agent_id, linked_id, channel_name, seq,
                   user_text, bot_text, interrupted, create_time
              FROM call_realtime_turn
             WHERE channel_name = #{channelName}
               AND delete_time = 0
             ORDER BY id DESC
             LIMIT #{limit}
             """)
    java.util.List<CallRealtimeTurnDO> listByChannelName(@Param("channelName") String channelName,
                                                         @Param("limit") int limit);
}
