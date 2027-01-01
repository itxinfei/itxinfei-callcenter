package com.itxinfei.callcenter.aster.service.realtime;

import com.itxinfei.callcenter.aster.dbs.dao.cdr.CallInfoDao;
import com.itxinfei.callcenter.aster.dbs.dao.realtime.CallRealtimeTurnDao;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDO;
import com.itxinfei.callcenter.aster.dbs.entity.realtime.CallRealtimeTurnDO;
import com.itxinfei.callcenter.aster.pojo.vo.cdr.CdrTurnVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import com.itxinfei.callcenter.platform.util.Fc;

import java.util.List;

/**
 * 轮次留档查询：按通话或按通道取回实时对话的轮次级记录。
 *
 * @author itxinfei（心飞为你飞）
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
    public List<CdrTurnVO> listByCallId(Long callId) {
        if (Fc.isNull(callId)) {
            return List.of();
        }
        CallInfoDO call = callInfoDao.getById(callId);
        if (call == null || Fc.isBlank(call.getLinkedId())) {
            return List.of();
        }
        // DEC-17：出参改 VO，基类内部字段不再外泄（链路排查用的 listByChannelName 仍为实体查询）
        return turnDao.listByLinkedId(call.getLinkedId()).stream().map(this::toVO).toList();
    }

    /** DO → 轮次出参 VO */
    private CdrTurnVO toVO(CallRealtimeTurnDO row) {
        CdrTurnVO vo = new CdrTurnVO();
        BeanUtils.copyProperties(row, vo);
        return vo;
    }

    /**
     * 按通道名取最近一段通话的轮次（倒序），链路排查用。
     */
    public List<CallRealtimeTurnDO> listByChannelName(String channelName) {
        return turnDao.listByChannelName(channelName, DEFAULT_CHANNEL_LIMIT);
    }
}
