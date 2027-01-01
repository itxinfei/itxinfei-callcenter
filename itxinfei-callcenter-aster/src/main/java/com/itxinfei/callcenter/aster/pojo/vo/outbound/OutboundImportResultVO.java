package com.itxinfei.callcenter.aster.pojo.vo.outbound;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 号码导入结果：成功入库之外，把禁呼剔除与重复跳过也回给前端，避免「导了 100 个只进去 92 个」说不清。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class OutboundImportResultVO {

    @Schema(description = "实际入库号码数")
    private int imported;

    @Schema(description = "命中禁呼名单被剔除的号码数")
    private int dncBlocked;

    @Schema(description = "任务开启去重时跳过的重复号码数（含与库内已有号码重复）")
    private int duplicateSkipped;

    public OutboundImportResultVO() {
    }

    public OutboundImportResultVO(int imported, int dncBlocked, int duplicateSkipped) {
        this.imported = imported;
        this.dncBlocked = dncBlocked;
        this.duplicateSkipped = duplicateSkipped;
    }
}
