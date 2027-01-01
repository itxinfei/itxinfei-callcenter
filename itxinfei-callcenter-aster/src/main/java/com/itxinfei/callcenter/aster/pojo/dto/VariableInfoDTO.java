package com.itxinfei.callcenter.aster.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 变量信息（variable_info JSON 数组元素，结构固定）
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "变量信息")
public class VariableInfoDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "变量标签")
    private String label;

    @Schema(description = "变量值")
    private String value;

    @Schema(description = "变量类型")
    private String type;

}
