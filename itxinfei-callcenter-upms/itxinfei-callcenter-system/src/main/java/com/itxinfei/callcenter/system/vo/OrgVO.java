package com.itxinfei.callcenter.system.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 组织视图对象。
 *
 * <p>DEC-17：只声明组织树页面在用的字段，不继承实体——继承会把基类内部口径
 * （tenantCode / createOrg / updateUser / updateTime / deleteTime / params）整包带进响应。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class OrgVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    private Long id;

    @Schema(description = "编码")
    private String code;

    @Schema(description = "名称")
    private String name;

    @Schema(description = "父级ID")
    private Long parentId;

    @Schema(description = "祖级ID")
    private String ancestorId;

    @Schema(description = "图标")
    private String icon;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "领导人名字")
    private String headName;

    @Schema(description = "领导人电话")
    private String headPhone;

    @Schema(description = "领导人邮箱")
    private String headEmail;

    @Schema(description = "联系人名字")
    private String contactName;

    @Schema(description = "联系人电话")
    private String contactPhone;

    @Schema(description = "联系人邮箱")
    private String contactEmail;

    @Schema(description = "地址")
    private String address;

    @Schema(description = "机构类型 字典 ORG_TYPE")
    private Integer type;

    @Schema(description = "备注说明")
    private String remark;

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    @Schema(description = "是否包含子节点")
    private Boolean hasChildren;

}
