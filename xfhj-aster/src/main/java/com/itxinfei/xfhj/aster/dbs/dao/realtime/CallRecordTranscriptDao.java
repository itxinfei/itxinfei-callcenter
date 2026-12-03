package com.itxinfei.xfhj.aster.dbs.dao.realtime;

import com.itxinfei.xfhj.aster.dbs.dao.realtime.mapper.CallRecordTranscriptMapper;
import com.itxinfei.xfhj.aster.dbs.entity.realtime.CallRecordTranscriptDO;
import com.itxinfei.xfhj.platform.dbs.service.JpowerServiceImpl;
import org.springframework.stereotype.Repository;

/**
 * 录音转写文本 DAO
 *
 * @author 心飞
 */
@Repository
public class CallRecordTranscriptDao extends JpowerServiceImpl<CallRecordTranscriptMapper, CallRecordTranscriptDO> {
}
