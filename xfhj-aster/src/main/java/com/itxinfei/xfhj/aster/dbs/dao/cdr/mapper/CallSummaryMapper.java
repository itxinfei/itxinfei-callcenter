package com.itxinfei.xfhj.aster.dbs.dao.cdr.mapper;

import com.mybatisflex.core.query.QueryWrapper;
import com.itxinfei.xfhj.aster.dbs.entity.cdr.CallSummaryDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import com.itxinfei.xfhj.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.xfhj.platform.dbs.mapper.XfhjBaseMapper;

/**
 * AI 通话摘要 Mapper
 *
 * @author 心飞
 */
@Mapper
public interface CallSummaryMapper extends XfhjBaseMapper<CallSummaryDO> {

    @NoSqlLog
    default long selectCountByQuery(QueryWrapper queryWrapper) {
        return XfhjBaseMapper.super.selectCountByQuery(queryWrapper);
    }

    /**
     * 复活该通话已逻辑删除的摘要行（delete_time 归 0），供重新生成复用。
     * 唯一键 uk_xfhj_summary_call 不含 delete_time，不复活直接 insert 必冲突。
     */
    @Update("UPDATE call_summary SET delete_time = 0 WHERE call_id = #{callId} AND delete_time <> 0")
    int reviveDeleted(@Param("callId") Long callId);
}
