package com.itxinfei.callcenter.aster.pojo.vo.trunk;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 中继查询条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class TrunkQueryVO {

    @Schema(description = "中继名称，模糊匹配")
    private String name;

    @Schema(description = "对端地址，模糊匹配")
    private String host;

    @Schema(description = "用途 1:呼入 2:呼出 3:双向")
    private Integer trunkType;

    @Schema(description = "对接方式 1:IP对接 2:账号认证")
    private Integer connectType;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
