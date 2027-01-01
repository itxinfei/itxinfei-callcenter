package com.itxinfei.callcenter.aster.dbs.dao.cdr.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.callcenter.aster.dbs.entity.cdr.CallSummaryDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

/**
 * AI 通话摘要 Mapper
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface CallSummaryMapper extends CallcenterBaseMapper<CallSummaryDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return CallcenterBaseMapper.super.selectCountByQuery(queryWrapper);
    }

    /**
     * 复活该通话已逻辑删除的摘要行（delete_time 归 0），供重新生成复用。
     * 唯一键 uk_itxinfei-callcenter_summary_call 不含 delete_time，不复活直接 insert 必冲突。
     */
    @Update("UPDATE call_summary SET delete_time = 0 WHERE call_id = #{callId} AND delete_time <> 0")
    int reviveDeleted(@Param("callId") Long callId);
}
