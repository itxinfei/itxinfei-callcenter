package com.itxinfei.callcenter.aster.pojo.vo.dnc;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * DNC 人工覆盖出参（分页与详情共用）。
 *
 * <p>只保留页面要用的字段；基类内部口径（tenant_code、create_user、delete_time 等）不外泄。</p>
 *
 * <p>expireTime 的语义由 effect 决定：single 命中即消费、day 为当日 23:59:59、permanent 为 NULL。
 * 后端统一推导，管理端不传失效时间。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "DNC 人工覆盖")
public class DncOverrideVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "覆盖ID")
    private Long id;

    @Schema(description = "号码，统一为纯数字")
    private String phone;

    @Schema(description = "模式 allow:放行 block:拉黑")
    private String mode;

    @Schema(description = "效力 single:单次 day:当日 permanent:永久")
    private String effect;

    @Schema(description = "失效时间；day 为当日 23:59:59，single/permanent 为 NULL")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime expireTime;

    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
}
