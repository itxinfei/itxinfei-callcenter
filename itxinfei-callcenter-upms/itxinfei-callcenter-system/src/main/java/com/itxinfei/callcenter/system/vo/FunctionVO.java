package com.itxinfei.callcenter.system.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.itxinfei.callcenter.platform.dbs.dictbind.annotation.Dict;

import java.io.Serial;
import java.io.Serializable;

/**
 * 菜单返回视图（DEC-17：不得继承实体）。
 *
 * <p>原实现为 {@code FunctionVO extends CoreFunction}，基类内部字段（tenantCode / createOrg /
 * createUser / updateUser / deleteTime / params）会随响应整包外泄。本类改为纯 POJO，
 * 只保留菜单树与权限判定用到的业务字段。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class FunctionVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    private Long id;

    @Schema(description = "客户端ID")
    private Long clientId;

    @Schema(description = "功能名称")
    private String functionName;

    @Schema(description = "别名")
    private String alias;

    @Schema(description = "编码")
    private String code;

    @Schema(description = "父级ID")
    private Long parentId;

    @Schema(description = "祖级ID")
    private String ancestorId;

    @Schema(description = "页面地址")
    private String route;

    @Schema(description = "页面路径")
    private String url;

    @Schema(description = "功能类型 字典：FUNCTION_TYPE")
    @Dict(name = "FUNCTION_TYPE")
    private Integer functionType;

    @Schema(description = "打开方式 字典DKFS")
    @Dict(name = "DKFS")
    private String target;

    @Schema(description = "是否隐藏")
    private Boolean isHide;

    @Schema(description = "图标")
    private String icon;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "说明")
    private String remark;

    @Schema(description = "模块概述")
    private String moudeSummary;

    @Schema(description = "操作说明")
    private String operateInstruction;

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    @Schema(description = "是否包含子节点")
    private Boolean hasChildren;

}
