package com.itxinfei.callcenter.aster.pojo.vo.number;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 号码查询条件
 *
 * @author itxinfei
 */
@Data
public class NumberQueryVO {

    @Schema(description = "号码，模糊匹配")
    private String phone;

    @Schema(description = "号码类型 1:主叫显号 2:被叫显号")
    private Integer type;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
