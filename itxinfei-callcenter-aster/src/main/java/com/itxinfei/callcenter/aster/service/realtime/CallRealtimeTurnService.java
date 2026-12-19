package com.itxinfei.callcenter.aster.service.realtime;

import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.dao.realtime.CallRealtimeTurnDao;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.realtime.CallRealtimeTurnDO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.List;

/**
 * 轮次留档查询：按通话或按通道取回实时对话的轮次级记录。
 *
 * @author itxinfei
 */
@Service
@RequiredArgsConstructor
public class CallRealtimeTurnService {

    private static final int DEFAULT_CHANNEL_LIMIT = 200;

    private final CallRealtimeTurnDao turnDao;
    private final CallInfoDao callInfoDao;

    /**
     * 某通电话的轮次列表（按轮次序号升序）；通话不存在返回空列表。
     */
    public List<CallRealtimeTurnDO> listByCallId(Long callId) {
        if (Fc.isNull(callId)) {
            return List.of();
        }
        CallInfoDO call = callInfoDao.getById(callId);
        if (call == null || Fc.isBlank(call.getLinkedId())) {
            return List.of();
        }
        return turnDao.listByLinkedId(call.getLinkedId());
    }

    /**
     * 按通道名取最近一段通话的轮次（倒序），链路排查用。
     */
    public List<CallRealtimeTurnDO> listByChannelName(String channelName) {
        return turnDao.listByChannelName(channelName, DEFAULT_CHANNEL_LIMIT);
    }
}
