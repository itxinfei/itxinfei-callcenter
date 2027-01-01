package com.itxinfei.callcenter.aster.service;

/**
 * CDR 导出审计（C4）：把「谁、什么条件、多少行、是否明文」落库，只记证据不做业务判定。
 *
 * @author itxinfei（心飞为你飞）
 */
public interface ICdrExportAuditService {

    /**
     * 记录一次导出。写库失败只记日志，绝不阻断导出本身。
     *
     * @param userId       导出人用户ID
     * @param userName     导出人姓名
     * @param querySummary 筛选条件摘要（号码按掩码口径）
     * @param rowCount     导出行数
     * @param plain        是否含明文号码
     */
    void record(Long userId, String userName, String querySummary, int rowCount, boolean plain);
}
