package com.itxinfei.callcenter.user.pojo;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 岗位详情出参（DEC-17：控制器不得裸返实体）。
 *
 * <p>与列表用的 {@link PostVO} 区分开：详情不再带 userNum，也不含租户与基类内部字段
 * （tenantCode / createOrg / createUser / updateUser / deleteTime / params）。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class PostDetailVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    private Long id;
    @Schema(description = "岗位名称")
    private String name;
    @Schema(description = "岗位编码")
    private String code;
    @Schema(description = "岗位类型 字典：POST_TYPE")
    private Integer type;
    @Schema(description = "排序")
    private Integer sort;
    @Schema(description = "岗位描述")
    private String describe;
    @Schema(description = "上岗条件")
    private String condition;
    @Schema(description = "是否启用")
    private Boolean status;
    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
    @Schema(description = "修改时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime updateTime;
}
