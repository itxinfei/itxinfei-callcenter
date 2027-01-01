package com.itxinfei.callcenter.aster.pojo.vo.agent;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户画像模版出参（分页与详情共用）。
 *
 * <p>DEC-17：{@code GET /agent-profile/page} 原来直接返回 {@code Pg<AgentProfileDO>}、
 * {@code GET /agent-profile/{id}} 直接返回 {@code AgentProfileDO}，基类内部字段一并外泄；
 * 本 VO 只保留列表/编辑要用的字段与 {@code createTime}。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "用户画像模版")
public class AgentProfileVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "画像模版ID")
    private Long id;

    @Schema(description = "标题")
    private String title;

    @Schema(description = "用户画像模版")
    private String template;

    @Schema(description = "是否启用")
    private Boolean enabled;

    @Schema(description = "姓名占位符")
    private String name;

    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
}
