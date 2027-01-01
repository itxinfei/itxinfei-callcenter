package com.itxinfei.callcenter.aster.service;

import com.itxinfei.callcenter.aster.pojo.vo.quality.QualityAppealQueryVO;
import com.itxinfei.callcenter.aster.pojo.vo.quality.QualityAppealVO;
import com.itxinfei.callcenter.platform.rsp.Pg;

/**
 * 质检申诉 Service：坐席对质检结果不认可时发起，质检主管复核；通过后可以顺带修正总分。
 *
 * @author itxinfei（心飞为你飞）
 */
public interface IQualityAppealService {

    /** 申诉分页：按状态与时间区间筛选 */
    Pg<QualityAppealVO> page(QualityAppealQueryVO query);

    /**
     * 提交申诉：校验质检记录存在；同一记录已有在办申诉时拒绝，避免重复拉扯
     *
     * @param inspectId 质检记录ID
     * @param reason    申诉理由
     * @return 是否成功
     */
    boolean submit(Long inspectId, String reason);

    /**
     * 复核申诉：仅待处理可操作；通过时可填修正总分改判原质检；驳回必须给回复
     *
     * @param id          申诉ID
     * @param pass        true 通过，false 驳回
     * @param reply      复核回复
     * @param revisedScore 修正总分 0-100，为空表示不改分
     * @param reviewer    复核人
     * @return 是否成功
     */
    boolean review(Long id, boolean pass, String reply, Integer revisedScore, String reviewer);
}
