package com.itxinfei.callcenter.aster.pojo.vo.number;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 呼入 DID 归属出参（分页与详情共用）。
 *
 * <p>DEC-17：{@code GET /did/page}、{@code GET /did/{id}} 原来直接返回 {@code CallDidDO}，
 * 基类内部字段一并外泄；本 VO 只保留页面要用的字段、两个列表展示用的名称与 {@code createTime}。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "呼入 DID 归属")
public class DidVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "DID ID")
    private Long id;

    @Schema(description = "DID 号码，全局唯一")
    private String phone;

    @Schema(description = "归属入站中继ID")
    private Long trunkId;

    @Schema(description = "绑定的呼入路由ID，为空时按号码匹配本租户 call_route")
    private Long routeId;

    @Schema(description = "说明")
    private String description;

    @Schema(description = "是否启用")
    private Boolean enabled;

    @Schema(description = "中继名称，列表展示用")
    private String trunkName;

    @Schema(description = "路由名称，列表展示用")
    private String routeName;

    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
}
