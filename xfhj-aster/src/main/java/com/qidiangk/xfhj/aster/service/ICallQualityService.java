package com.qidiangk.xfhj.aster.service;

import com.qidiangk.xfhj.aster.dbs.entity.quality.QualityInspectDO;
import com.qidiangk.xfhj.aster.pojo.vo.quality.QualityInspectQueryVO;
import com.qidiangk.xfhj.aster.pojo.vo.quality.QualitySummaryVO;
import top.jpower.core.dbs.service.BaseService;
import top.jpower.core.util.rsp.Pg;

/**
 * 录音质检 Service
 *
 * @author 心飞
 */
public interface ICallQualityService extends BaseService<QualityInspectDO> {

    Pg<QualityInspectDO> page(QualityInspectQueryVO query);

    QualityInspectDO detail(Long id);

    /** 质检汇总：时间区间内总量、等级分布、五项均分、质检人工作量 */
    QualitySummaryVO summary(String beginTime, String endTime);

    /** 新建质检：校验通话存在、一条通话只允许一条有效质检，并按 5 项得分算总分与等级 */
    boolean create(QualityInspectDO inspect);

    boolean update(QualityInspectDO inspect);

    boolean delete(Long id);
}
