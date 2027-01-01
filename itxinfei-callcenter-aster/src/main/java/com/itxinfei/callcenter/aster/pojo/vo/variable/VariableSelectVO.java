package com.itxinfei.callcenter.aster.pojo.vo.variable;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.core.handler.JacksonTypeHandler;
import com.itxinfei.callcenter.aster.pojo.dto.VariableInfoDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 智能体变量下拉列表 VO（仅已启用）
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "智能体变量下拉列表 VO")
public class VariableSelectVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "变量ID")
    private Long id;

    @Schema(description = "名称")
    private String name;

    @Schema(description = "变量信息")
    @Column(typeHandler = JacksonTypeHandler.class)
    private List<VariableInfoDTO> variableInfo;

}
