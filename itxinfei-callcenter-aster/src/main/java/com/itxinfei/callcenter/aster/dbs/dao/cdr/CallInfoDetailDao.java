package com.itxinfei.callcenter.aster.dbs.dao.cdr;


import com.itxinfei.callcenter.aster.constants.CallMessageTypeEnum;
import com.itxinfei.callcenter.aster.dbs.dao.cdr.mapper.CallInfoDetailMapper;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallInfoDetailDO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;

import java.util.List;

@Repository
public class CallInfoDetailDao extends CallcenterCrudService<CallInfoDetailMapper, CallInfoDetailDO> {

    /**
     * 根据通话记录ID查询
     */
    public List<CallInfoDetailDO> listByCallInfoId(Long id) {
        return super.list(Wrappers.getQueryWrapper().eq(CallInfoDetailDO::getCallId, id).orderBy(CallInfoDetailDO::getCreateTime).asc());
    }

    /**
     * 该通话是否已有 AI 实时对话文本（用户消息 / 客服消息）。
     * <p>转接通知不算：AI 转人工后坐席段的对话不写明细，只凭 TRANSFER 行跳过录音转写会让人工段文本丢失。</p>
     */
    public boolean existsAiText(Long callId) {
        return super.exists(Wrappers.getQueryWrapper()
                .eq(CallInfoDetailDO::getCallId, callId)
                .in(CallInfoDetailDO::getType, List.of(
                        CallMessageTypeEnum.USER.toValue(),
                        CallMessageTypeEnum.KF.toValue())));
    }
}
