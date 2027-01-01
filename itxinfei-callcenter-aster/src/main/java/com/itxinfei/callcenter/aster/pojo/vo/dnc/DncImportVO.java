package com.itxinfei.callcenter.aster.pojo.vo.dnc;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 禁呼名单批量导入
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class DncImportVO {

    @Schema(description = "号码文本，换行/逗号/分号分隔，支持 +86 前缀与空格横线括号")
    @NotBlank(message = "号码不能为空")
    private String phones;

    @Schema(description = "整批共享备注；留空则只按来源区分")
    private String remark;
}
