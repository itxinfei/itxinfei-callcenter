package com.itxinfei.callcenter.aster.dbs.dao.quality;

import com.itxinfei.callcenter.aster.dbs.dao.quality.mapper.QualityAppealMapper;
import com.itxinfei.callcenter.aster.dbs.entity.quality.QualityAppealDO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.QualityAppealQueryVO;
import org.springframework.stereotype.Repository;
import com.itxinfei.callcenter.platform.dbs.page.PaginationContext;
import com.itxinfei.callcenter.platform.dbs.service.CallcenterCrudService;
import com.itxinfei.callcenter.platform.dbs.support.BaseDaoWrapper;
import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.platform.rsp.Pg;
import com.itxinfei.callcenter.platform.util.Fc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 质检申诉 Dao
 *
 * @author itxinfei（心飞为你飞）
 */
@Repository
public class QualityAppealDao extends CallcenterCrudService<QualityAppealMapper, QualityAppealDO>
        implements BaseDaoWrapper<QualityAppealDO> {

    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 申诉分页：按状态与申诉时间区间筛选，新的在前
     *
     * @param query 查询条件
     * @return 分页列表
     */
    public Pg<QualityAppealDO> page(QualityAppealQueryVO query) {
        LocalDateTime[] range = dayRange(query.getBeginTime(), query.getEndTime());
        return getMapper().pageAs(PaginationContext.page(),
                Wrappers.getQueryWrapper()
                        .eq(QualityAppealDO::getStatus, query.getStatus(), !Fc.isNull(query.getStatus()))
                        .ge(QualityAppealDO::getCreateTime, range[0], range[0] != null)
                        .le(QualityAppealDO::getCreateTime, range[1], range[1] != null)
                        .orderBy(QualityAppealDO::getCreateTime).desc(), QualityAppealDO.class);
    }

    /**
     * 解析时间区间：只给日期按当天 00:00~23:59:59，兼容带时分秒；解析不了当没传
     */
    private LocalDateTime[] dayRange(String beginTime, String endTime) {
        return new LocalDateTime[]{parseDay(beginTime, true), parseDay(endTime, false)};
    }

    private LocalDateTime parseDay(String text, boolean start) {
        if (Fc.isBlank(text)) {
            return null;
        }
        try {
            return LocalDateTime.parse(text.trim(), DATETIME);
        } catch (DateTimeParseException ignored) {
            // 落到这里说明只给了日期，按当天起止补齐
        }
        try {
            LocalDate date = LocalDate.parse(text.trim());
            return start ? date.atStartOfDay() : date.atTime(LocalTime.of(23, 59, 59));
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
