package com.itxinfei.callcenter.aster.pojo.vo.agent;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 用户画像模版查询条件
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "用户画像模版查询条件")
public class AgentProfileQueryVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "标题，模糊匹配")
    private String title;

    @Schema(description = "启用状态")
    private Boolean enabled;
}
