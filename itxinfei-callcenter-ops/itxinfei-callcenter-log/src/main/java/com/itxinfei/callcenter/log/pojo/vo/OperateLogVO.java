package com.itxinfei.callcenter.log.pojo.vo;

import cn.hutool.core.date.DatePattern;
import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 操作日志出参（DEC-17：控制器不得裸返实体）。
 *
 * <p>字段与前端 {@code apis/log.ts} 的 OperateLog 契约一一对应；基类内部字段
 * （createOrg / createUser / updateUser / deleteTime / params）不再外泄。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@Data
public class OperateLogVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    private Long id;
    @Schema(description = "服务名称")
    private String serverName;
    @Schema(description = "服务器ip")
    private String serverIp;
    @Schema(description = "服务器名")
    private String serverHost;
    @Schema(description = "环境")
    private String env;
    @Schema(description = "请求url")
    private String url;
    @Schema(description = "操作方式")
    private String method;
    @Schema(description = "方法类")
    private String methodClass;
    @Schema(description = "方法名")
    private String methodName;
    @Schema(description = "请求参数")
    private String param;
    @Schema(description = "操作IP地址")
    private String operIp;
    @Schema(description = "操作人员")
    private String operName;
    @Schema(description = "操作人员类型，是系统用户还是业务用户 0系统1业务2白名单")
    private Integer operUserType;
    @Schema(description = "操作客户端")
    private String clientCode;
    @Schema(description = "操作标题")
    private String title;
    @Schema(description = "业务类型")
    private String businessType;
    @Schema(description = "返回内容")
    private String returnContent;
    @Schema(description = "操作状态（0正常 1异常）")
    private Integer status;
    @Schema(description = "错误消息")
    private String errorMsg;
    @Schema(description = "记录ID")
    private String recordId;
    @Schema(description = "记录内容")
    private String content;
    @Schema(description = "创建时间")
    @JSONField(format = DatePattern.NORM_DATETIME_PATTERN)
    @JsonFormat(shape = JsonFormat.Shape.STRING, timezone = "GMT+8", pattern = DatePattern.NORM_DATETIME_PATTERN, locale = "zh_CN")
    private LocalDateTime createTime;
}
