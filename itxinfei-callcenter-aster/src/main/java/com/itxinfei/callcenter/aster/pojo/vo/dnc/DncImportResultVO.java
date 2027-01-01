package com.itxinfei.callcenter.aster.pojo.vo.dnc;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 禁呼名单导入结果：把实际入库数与跳过数（批内重复 + 库内已存在）回给前端，
 * 避免「贴了 100 个只进去 92 个」说不清。
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class DncImportResultVO {

    @Schema(description = "实际新增的号码数")
    private int imported;

    @Schema(description = "跳过的号码数（批内重复 + 已在名单中，含已停用记录）")
    private int duplicateSkipped;

    public DncImportResultVO() {
    }

    public DncImportResultVO(int imported, int duplicateSkipped) {
        this.imported = imported;
        this.duplicateSkipped = duplicateSkipped;
    }
}
