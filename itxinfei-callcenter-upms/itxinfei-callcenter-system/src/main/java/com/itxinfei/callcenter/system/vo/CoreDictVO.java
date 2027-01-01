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
 * 字典出参（DEC-17：控制器不得裸返实体）。用于 {@code /core/dict/getDict/{id}} 详情。
 *
 * <p>不含租户字段与基类内部字段（tenantCode / createOrg / createUser / updateUser /
 * deleteTime / params）。列表场景另有 DictVO。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class CoreDictVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    private Long id;
    @Schema(description = "字典类型编码")
    private String dictTypeCode;
    @Schema(description = "字典编码")
    private String code;
    @Schema(description = "字典名称")
    private String name;
    @Schema(description = "语言类型 字典YYZL")
    private String locale;
    @Schema(description = "是否停用")
    private Boolean isStop;
    @Schema(description = "备注")
    private String note;
    @Schema(description = "排序")
    private Integer sortNum;
    @Schema(description = "父级ID")
    private Long parentId;
    @Schema(description = "级别")
    private Integer dictLevel;
    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
    @Schema(description = "修改时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime updateTime;
}
