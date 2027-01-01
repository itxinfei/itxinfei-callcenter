package com.itxinfei.callcenter.aster.pojo.vo.trunk;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.itxinfei.callcenter.aster.constants.TrunkConnectTypeEnum;
import com.itxinfei.callcenter.aster.constants.TrunkTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 线路中继出参（分页、列表与详情共用）。
 *
 * <p>DEC-17：{@code GET /trunk/page}、{@code GET /trunk/list}、{@code GET /trunk/{id}}
 * 原来直接返回 {@code CallTrunkDO}，基类内部字段一并外泄；本 VO 只保留页面要用的字段、
 * 派生端点标识与 {@code createTime}。认证密码与实体一致——只写不回显，编辑留空表示沿用原密码。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
@Schema(description = "线路中继")
public class TrunkVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "中继ID")
    private Long id;

    @Schema(description = "中继名称")
    private String name;

    @Schema(description = "用途 1:呼入 2:呼出 3:双向")
    private TrunkTypeEnum trunkType;

    @Schema(description = "对接方式 1:IP对接 2:账号认证")
    private TrunkConnectTypeEnum connectType;

    @Schema(description = "对端地址：IP/CIDR 或域名")
    private String host;

    @Schema(description = "对端端口")
    private Integer port;

    @Schema(description = "传输协议 udp/tcp/tls")
    private String transport;

    @Schema(description = "线路号码")
    private String lineNumber;

    @Schema(description = "认证账号")
    private String authUsername;

    @Schema(description = "出局 From 用户")
    private String fromUser;

    @Schema(description = "出局 From 域")
    private String fromDomain;

    @Schema(description = "被叫号码前缀")
    private String prefix;

    @Schema(description = "外地号码是否补 0")
    private Boolean addZero;

    @Schema(description = "最大注册联系人数")
    private Integer maxContacts;

    @Schema(description = "外呼等待接听秒数")
    private Integer waitAnswerSeconds;

    @Schema(description = "描述")
    private String description;

    @Schema(description = "是否启用")
    private Boolean enabled;

    @Schema(description = "Asterisk 端点 ID，路由目标值用它")
    private String endpoint;

    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
}
