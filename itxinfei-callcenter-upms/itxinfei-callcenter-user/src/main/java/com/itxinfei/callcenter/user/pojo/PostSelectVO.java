package com.itxinfei.callcenter.user.pojo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 岗位下拉信息
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class PostSelectVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    private Long id;
    @Schema(description = "名称")
    private String name;
    @Schema(description = "编号")
    private String code;
}
