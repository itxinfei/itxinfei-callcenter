package com.itxinfei.callcenter.aster.dbs.dao.eval.mapper;

import com.itxinfei.callcenter.aster.dbs.entity.eval.ServiceEvalRecordDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.itxinfei.callcenter.platform.dbs.config.annotation.NoSqlLog;
import com.itxinfei.callcenter.platform.dbs.mapper.CallcenterBaseMapper;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 服务评价记录 Mapper
 *
 * @author itxinfei（心飞为你飞）
 */
@Mapper
public interface ServiceEvalRecordMapper extends CallcenterBaseMapper<ServiceEvalRecordDO> {

    /**
     * 本月概览聚合。
     * <p>
     * 统计口径与前端展示保持一致：参评率 = 已评价 / 有效记录；均分只算已评价记录；满意率 = 分值 4-5 / 已评价。
     * 一次查询取回四个指标，避免把整月记录加载进内存。
     * </p>
     * <p>手写 SQL 不走 MP 拦截器，软删与租户条件必须显式声明，否则会把已删/跨租户记录计入（D-T4-01）。</p>
     *
     * @param from 本月起始时间
     * @return total/evaluated/satisfied/avgScore
     */
    @Select("""
            SELECT COUNT(*) AS total,
                   COALESCE(SUM(CASE WHEN evaluated = TRUE THEN 1 ELSE 0 END), 0) AS evaluated,
                   COALESCE(SUM(CASE WHEN score >= 4 THEN 1 ELSE 0 END), 0) AS satisfied,
                   AVG(score) AS avgScore
            FROM call_satisfaction
            WHERE create_time >= #{from}
              AND delete_time = 0
              AND (#{tenantCode} IS NULL OR tenant_code = #{tenantCode})
            """)
    @NoSqlLog
    Map<String, Object> summaryOfMonth(@Param("from") LocalDateTime from,
                                       @Param("tenantCode") String tenantCode);
}
