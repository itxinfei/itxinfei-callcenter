package com.itxinfei.callcenter.aster.pojo.vo.number;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * DID 查询条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class DidQueryVO {

    @Schema(description = "DID 号码，模糊匹配")
    private String phone;

    @Schema(description = "归属中继ID")
    private Long trunkId;

    @Schema(description = "绑定路由ID")
    private Long routeId;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
