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
 * 字典类型出参（DEC-17：控制器不得裸返实体）。用于 {@code /core/dict/getDictType/{id}} 详情。
 *
 * <p>不含基类内部字段（createOrg / createUser / updateUser / deleteTime / params）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class CoreDictTypeVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    private Long id;
    @Schema(description = "字典类型编码")
    private String dictTypeCode;
    @Schema(description = "字典类型名称")
    private String dictTypeName;
    @Schema(description = "备注")
    private String note;
    @Schema(description = "是否允许删除")
    private Boolean delEnabled;
    @Schema(description = "排序")
    private Integer sortNum;
    @Schema(description = "父级ID")
    private Long parentId;
    @Schema(description = "是否树形结构")
    private Boolean isTree;
    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
    @Schema(description = "修改时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime updateTime;
}
