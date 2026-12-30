package com.itxinfei.callcenter.aster.pojo.vo.dnc;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * DNC 人工覆盖查询条件
 *
 * @author itxinfei
 */
@Data
public class DncOverrideQueryVO {

    @Schema(description = "号码，模糊匹配")
    private String phone;

    @Schema(description = "模式 allow:放行 block:拉黑")
    private String mode;

    @Schema(description = "效力 single:单次 day:当日 permanent:永久")
    private String effect;
}
