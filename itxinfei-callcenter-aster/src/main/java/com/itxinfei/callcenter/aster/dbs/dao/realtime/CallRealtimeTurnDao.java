package com.itxinfei.callcenter.aster.dbs.dao.realtime;

import com.itxinfei.callcenter.aster.dbs.dao.realtime.mapper.CallRealtimeTurnMapper;
import com.itxinfei.callcenter.aster.dbs.entity.realtime.CallRealtimeTurnDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;

import java.util.List;

/**
 * 实时对话轮次留档 DAO。
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallRealtimeTurnDao extends CallcenterCrudService<CallRealtimeTurnMapper, CallRealtimeTurnDO> {

    /**
     * 某通电话的轮次列表，按轮次序号升序；linkedId 为空时返回空列表，避免全表扫。
     */
    public List<CallRealtimeTurnDO> listByLinkedId(String linkedId) {
        if (linkedId == null || linkedId.isBlank()) {
            return List.of();
        }
        return getMapper().listByLinkedId(linkedId.trim());
    }

    /**
     * 按通道名取最近一段通话的轮次（倒序），排查用。
     */
    public List<CallRealtimeTurnDO> listByChannelName(String channelName, int limit) {
        if (channelName == null || channelName.isBlank() || limit <= 0) {
            return List.of();
        }
        return getMapper().listByChannelName(channelName.trim(), Math.min(limit, 500));
    }
}
