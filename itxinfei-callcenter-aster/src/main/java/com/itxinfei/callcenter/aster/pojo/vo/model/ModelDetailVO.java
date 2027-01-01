package com.itxinfei.callcenter.aster.pojo.vo.model;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.itxinfei.callcenter.aster.constants.DictTypeConstants;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.itxinfei.callcenter.platform.dbs.dictbind.annotation.Dict;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 模型详情出参。
 *
 * <p>DEC-17：模型详情原来直接返回 {@code ModelDO}，把基类内部字段（tenantCode / createOrg /
 * updateUser / updateTime / params 等）一并带进了浏览器；本 VO 只保留页面真正要用的字段。</p>
 *
 * <p>{@code apiKey} 只给掩码值（与列表口径一致），编辑时留空即表示不修改；
 * {@code type} 与列表 VO 对齐输出字符串，避免同一实体在列表/详情两处类型不一致。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "模型详情")
public class ModelDetailVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "模型ID")
    private Long id;

    @Schema(description = "模型名称")
    private String name;

    @Schema(description = "厂商")
    @Dict(name = DictTypeConstants.MODEL_PROVIDER)
    private String provider;

    @Schema(description = "接入协议")
    @Dict(name = DictTypeConstants.MODEL_PROTOCOL)
    private String protocol;

    @Schema(description = "模型类型")
    @Dict(name = DictTypeConstants.MODEL_TYPE)
    private String type;

    @Schema(description = "模型名")
    private String model;

    @Schema(description = "模型地址")
    private String url;

    @Schema(description = "模型KEY掩码，留空表示不修改")
    private String apiKey;

    @Schema(description = "单通时长上限（秒），null 继承，0 不限")
    private Integer maxCallSeconds;

    @Schema(description = "单日额度上限（秒），null 继承，0 不限")
    private Integer maxDailySeconds;

    @Schema(description = "输入 token 千 token 单价（元）")
    private BigDecimal promptPricePer1k;

    @Schema(description = "输出 token 千 token 单价（元）")
    private BigDecimal completionPricePer1k;

    @Schema(description = "创建人")
    private Long createUser;

    @Schema(description = "创建时间")
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    private LocalDateTime createTime;
}
