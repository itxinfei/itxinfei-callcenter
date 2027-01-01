package com.itxinfei.callcenter.system.vo;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 数据权限出参（DEC-17：控制器不得裸返实体）。
 *
 * <p>不含基类内部字段（createOrg / createUser / updateUser / deleteTime / params）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class CoreDataScopeVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    private Long id;
    @Schema(description = "菜单ID")
    private Long menuId;
    @Schema(description = "权限编号")
    private String scopeCode;
    @Schema(description = "数据权限名称")
    private String scopeName;
    @Schema(description = "数据权限类名")
    private String scopeClass;
    @Schema(description = "数据权限字段")
    private String scopeColumn;
    @Schema(description = "数据权限类型 字典：DATA_SCOPE_TYPE")
    private Integer scopeType;
    @Schema(description = "数据权限值域")
    private String scopeValue;
    @Schema(description = "是否所有角色都执行")
    private Boolean allRole;
    @Schema(description = "备注")
    private String note;
    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
    @Schema(description = "修改时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime updateTime;
}
