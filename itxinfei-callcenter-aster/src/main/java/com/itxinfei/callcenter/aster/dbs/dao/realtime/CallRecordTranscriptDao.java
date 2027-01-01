package com.itxinfei.callcenter.aster.dbs.dao.realtime;

import com.itxinfei.callcenter.aster.dbs.dao.realtime.mapper.CallRecordTranscriptMapper;
import com.itxinfei.callcenter.aster.dbs.entity.realtime.CallRecordTranscriptDO;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import org.springframework.stereotype.Repository;

/**
 * 录音转写文本 DAO
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class CallRecordTranscriptDao extends CallcenterCrudService<CallRecordTranscriptMapper, CallRecordTranscriptDO> {
}
