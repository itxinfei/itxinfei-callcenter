package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.dbs.entity.quality.QualitySampleDO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.QualitySampleVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.SampleItemVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.SampleQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.SampleSaveVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.ReviewVO;
import com.itxinfei.callcenter.platform.rsp.Pg;

/**
 * 质检抽检与复核服务
 *
 * @author itxinfei（心飞为你飞）
 */
public interface IQualitySampleService {

    /**
     * 创建抽检任务（只登记，执行走 run）
     */
    boolean create(SampleSaveVO vo);

    /**
     * 每日自动抽检：读质检设置，开启时按昨日通话以设定比例自动生成一次抽检任务。
     * 由定时任务在凌晨触发；同一天重复触发靠任务名去重，不会重复抽。
     *
     * @return 新建的抽检任务；设置未开启时返回 null
     */
    QualitySampleDO autoSampleDaily();

    /**
     * 执行抽检：随机抽取已接通且未质检的通话，逐条自动质检并生成复核明细
     */
    void run(Long id);

    /**
     * 任务分页
     */
    Pg<QualitySampleVO> page(SampleQueryVO query);

    /**
     * 明细分页（带号码/分数/复核状态）
     */
    Pg<SampleItemVO> items(Long sampleId);

    /**
     * 复核：改分并回写质检记录，明细标记已复核
     */
    void review(Long itemId, ReviewVO vo);

    /**
     * 删除任务（明细一并清掉）
     */
    boolean delete(Long id);
}
